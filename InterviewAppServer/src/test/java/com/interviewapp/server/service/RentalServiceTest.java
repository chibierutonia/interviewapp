package com.interviewapp.server.service;

import com.interviewapp.server.TestData;
import com.interviewapp.server.dao.CarRepository;
import com.interviewapp.server.dao.RentalRepository;
import com.interviewapp.server.model.Car;
import com.interviewapp.server.model.CarType;
import com.interviewapp.server.model.Rental;
import com.interviewapp.server.model.RentalPeriod;
import com.interviewapp.server.model.RentalStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit test for {@link RentalService} (service layer).
 *
 * <p>Uses Mockito to mock the repositories and a fixed {@link Clock}.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("RentalService – Service Layer Tests")
class RentalServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 9, 0);
    private static final RentalPeriod PERIOD = new RentalPeriod(NOW.plusDays(1), 2);

    @Mock
    private CarRepository carRepository;

    @Mock
    private RentalRepository rentalRepository;

    private RentalService rentalService;
    private Car car;

    @BeforeEach
    void setUp() {
        rentalService = new RentalService(carRepository, rentalRepository, clockAt(NOW));
        car = new Car(CarType.SUV, "SUV-001");
        ReflectionTestUtils.setField(car, "id", 1L);
    }

    private static Clock clockAt(LocalDateTime time) {
        ZoneId zone = ZoneId.systemDefault();
        return Clock.fixed(time.atZone(zone).toInstant(), zone);
    }

    @Test
    @DisplayName("reserve() should lock the car and save a 10-minute reservation when the car is free")
    void givenFreeCar_whenReserve_thenLockedAndReservationSaved() {
        // Arrange
        when(carRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(car));
        when(rentalRepository.existsActiveOverlapping(1L, PERIOD.start(), PERIOD.end(), NOW)).thenReturn(false);
        when(rentalRepository.save(any(Rental.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        Rental result = rentalService.reserve(1L, PERIOD);

        // Assert
        assertThat(result.getStatus()).isEqualTo(RentalStatus.RESERVED);
        assertThat(result.getReservedUntil()).isEqualTo(NOW.plusMinutes(10));
        assertThat(result.getCar()).isSameAs(car);
        verify(carRepository).findByIdForUpdate(1L);
    }

    @Test
    @DisplayName("reserve() should fail with CarUnavailableException when an active rental overlaps")
    void givenOverlappingRental_whenReserve_thenCarUnavailable() {
        // Arrange
        when(carRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(car));
        when(rentalRepository.existsActiveOverlapping(1L, PERIOD.start(), PERIOD.end(), NOW)).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> rentalService.reserve(1L, PERIOD)).isInstanceOf(CarUnavailableException.class);
        verify(rentalRepository, never()).save(any());
    }

    @Test
    @DisplayName("reserve() should reject a period starting in the past")
    void givenPastStart_whenReserve_thenIllegalArgument() {
        RentalPeriod past = new RentalPeriod(NOW.minusHours(1), 1);

        assertThatThrownBy(() -> rentalService.reserve(1L, past)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(carRepository, rentalRepository);
    }

    /** Stubs the lookups book()/cancelReservation() perform: car ID, car lock, then the rental. */
    private void givenRentalWithId7(Rental rental) {
        when(rentalRepository.findCarIdById(7L)).thenReturn(Optional.of(1L));
        when(carRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(car));
        when(rentalRepository.findById(7L)).thenReturn(Optional.of(rental));
    }

    @Test
    @DisplayName("book() should lock the car before loading the reservation, then book it with the customer's details")
    void givenUnexpiredReservation_whenBook_thenLockedThenBooked() {
        // Arrange
        Rental reservation = Rental.reserve(car, PERIOD, NOW.minusMinutes(5));
        givenRentalWithId7(reservation);

        // Act
        Rental result = rentalService.book(7L, TestData.BOOKING);

        // Assert
        assertThat(result.getStatus()).isEqualTo(RentalStatus.BOOKED);
        assertThat(result.getCustomer()).isEqualTo(TestData.CUSTOMER);
        var order = inOrder(carRepository, rentalRepository);
        order.verify(carRepository).findByIdForUpdate(1L);
        order.verify(rentalRepository).findById(7L);
    }

    @Test
    @DisplayName("book() should fail with ReservationExpiredException after the 10-minute hold")
    void givenExpiredReservation_whenBook_thenReservationExpired() {
        // Arrange
        Rental reservation = Rental.reserve(car, PERIOD, NOW.minusMinutes(10));
        givenRentalWithId7(reservation);

        // Act & Assert
        assertThatThrownBy(() -> rentalService.book(7L, TestData.BOOKING)).isInstanceOf(ReservationExpiredException.class);
        assertThat(reservation.getStatus()).isEqualTo(RentalStatus.RESERVED);
    }

    @Test
    @DisplayName("book() should fail with InvalidRentalStateException for a booked rental")
    void givenBookedRental_whenBook_thenAlreadyBooked() {
        // Arrange
        Rental booked = Rental.reserve(car, PERIOD, NOW);
        booked.book(NOW, TestData.BOOKING);
        givenRentalWithId7(booked);

        // Act & Assert
        assertThatThrownBy(() -> rentalService.book(7L, TestData.BOOKING)).isInstanceOf(InvalidRentalStateException.class);
    }

    @Test
    @DisplayName("book() should fail with NotFoundException for an unknown rental")
    void givenUnknownRental_whenBook_thenNotFound() {
        when(rentalRepository.findCarIdById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> rentalService.book(7L, TestData.BOOKING)).isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("book() should fail with InvalidRentalStateException for a cancelled reservation")
    void givenCancelledReservation_whenBook_thenInvalidState() {
        Rental cancelled = Rental.reserve(car, PERIOD, NOW);
        cancelled.cancel(NOW);
        givenRentalWithId7(cancelled);

        assertThatThrownBy(() -> rentalService.book(7L, TestData.BOOKING)).isInstanceOf(InvalidRentalStateException.class);
        assertThat(cancelled.getCustomer()).isNull();
    }

    @Test
    @DisplayName("cancel() should lock the car and mark a reservation as cancelled (kept, not deleted)")
    void givenReservation_whenCancel_thenCancelled() {
        // Arrange
        Rental reservation = Rental.reserve(car, PERIOD, NOW);
        givenRentalWithId7(reservation);

        // Act
        Rental result = rentalService.cancel(7L);

        // Assert
        assertThat(result.getStatus()).isEqualTo(RentalStatus.CANCELLED);
        assertThat(result.getCancelledAt()).isEqualTo(NOW);
        verify(carRepository).findByIdForUpdate(1L);
        verify(rentalRepository, never()).delete(any());
    }

    @Test
    @DisplayName("cancel() should cancel a booking before pick-up, keeping the customer's details")
    void givenBookingBeforePickUp_whenCancel_thenCancelled() {
        // Arrange
        Rental booked = Rental.reserve(car, PERIOD, NOW);
        booked.book(NOW, TestData.BOOKING);
        givenRentalWithId7(booked);

        // Act
        Rental result = rentalService.cancel(7L);

        // Assert
        assertThat(result.getStatus()).isEqualTo(RentalStatus.CANCELLED);
        assertThat(result.getCustomer()).isEqualTo(TestData.CUSTOMER);
    }

    @Test
    @DisplayName("cancel() should refuse to cancel a booking whose rental has already started")
    void givenStartedBooking_whenCancel_thenInvalidState() {
        // Arrange: booked yesterday for a period that started an hour ago
        Rental started = Rental.reserve(car, new RentalPeriod(NOW.minusHours(1), 2), NOW.minusDays(1));
        started.book(NOW.minusDays(1), TestData.BOOKING);
        givenRentalWithId7(started);

        // Act & Assert
        assertThatThrownBy(() -> rentalService.cancel(7L)).isInstanceOf(InvalidRentalStateException.class);
        assertThat(started.getStatus()).isEqualTo(RentalStatus.BOOKED);
    }

    @Test
    @DisplayName("cancel() should refuse to cancel twice")
    void givenCancelledRental_whenCancel_thenInvalidState() {
        Rental cancelled = Rental.reserve(car, PERIOD, NOW);
        cancelled.cancel(NOW);
        givenRentalWithId7(cancelled);

        assertThatThrownBy(() -> rentalService.cancel(7L)).isInstanceOf(InvalidRentalStateException.class);
    }

    @Test
    @DisplayName("getActiveRentals() should query active, unfinished rentals as of the clock's now")
    void givenActiveRentals_whenListing_thenRepositoryQueriedWithNow() {
        Rental reservation = Rental.reserve(car, PERIOD, NOW);
        when(rentalRepository.findActiveNotEnded(NOW)).thenReturn(List.of(reservation));

        assertThat(rentalService.getActiveRentals()).containsExactly(reservation);
        verifyNoInteractions(carRepository);
    }
}
