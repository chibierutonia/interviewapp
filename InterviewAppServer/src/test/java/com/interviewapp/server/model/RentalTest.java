package com.interviewapp.server.model;

import com.interviewapp.server.TestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit test for the {@link Rental} and {@link RentalPeriod} domain logic.
 */
@DisplayName("Rental – Model Tests")
class RentalTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 9, 0);
    private static final RentalPeriod PERIOD = new RentalPeriod(LocalDateTime.of(2026, 12, 2, 10, 0), 3);
    private static final Car CAR = new Car(CarType.SUV, "SUV-001");

    @Test
    @DisplayName("RentalPeriod should end the same time of day after the given number of days")
    void givenPeriod_whenGettingEnd_thenStartPlusDays() {
        assertThat(PERIOD.end()).isEqualTo(LocalDateTime.of(2026, 12, 5, 10, 0));
    }

    @Test
    @DisplayName("RentalPeriod should reject durations outside 1–30 days")
    void givenInvalidDuration_whenCreatingPeriod_thenThrows() {
        assertThatThrownBy(() -> new RentalPeriod(NOW, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RentalPeriod(NOW, 31)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("reserve() should create a reservation held for 10 minutes")
    void givenCar_whenReserved_thenHeldForTenMinutes() {
        Rental rental = Rental.reserve(CAR, PERIOD, NOW);

        assertThat(rental.getStatus()).isEqualTo(RentalStatus.RESERVED);
        assertThat(rental.getReservedUntil()).isEqualTo(NOW.plusMinutes(10));
        assertThat(rental.getPeriod()).isEqualTo(PERIOD);
        assertThat(rental.isActive(NOW.plusMinutes(9))).isTrue();
        assertThat(rental.isExpired(NOW.plusMinutes(10))).isTrue();
    }


    @Test
    @DisplayName("book() should confirm an unexpired reservation with the customer's details; it then never expires")
    void givenUnexpiredReservation_whenBooked_thenBookedPermanentlyWithDetails() {
        Rental rental = Rental.reserve(CAR, PERIOD, NOW);

        rental.book(NOW.plusMinutes(5), TestData.BOOKING);

        assertThat(rental.getStatus()).isEqualTo(RentalStatus.BOOKED);
        assertThat(rental.getReservedUntil()).isNull();
        assertThat(rental.getCustomer()).isEqualTo(TestData.CUSTOMER);
        assertThat(rental.getPaymentType()).isEqualTo(PaymentType.SMILES);
        assertThat(rental.getExtras()).containsExactly(ExtraFeature.WASH_AFTER_USE);
        assertThat(rental.isActive(NOW.plusDays(30))).isTrue();
        assertThat(rental.getHoldRemaining(NOW.plusMinutes(5))).isEmpty();
    }

    @Test
    @DisplayName("book() should reject an expired reservation")
    void givenExpiredReservation_whenBooked_thenThrows() {
        Rental rental = Rental.reserve(CAR, PERIOD, NOW);

        assertThatThrownBy(() -> rental.book(NOW.plusMinutes(10), TestData.BOOKING))
                .isInstanceOf(IllegalStateException.class);
        assertThat(rental.getStatus()).isEqualTo(RentalStatus.RESERVED);
        assertThat(rental.getCustomer()).isNull();
    }

    @Test
    @DisplayName("book() should reject a rental that is already booked")
    void givenBookedRental_whenBookedAgain_thenThrows() {
        Rental rental = Rental.reserve(CAR, PERIOD, NOW);
        rental.book(NOW, TestData.BOOKING);

        assertThatThrownBy(() -> rental.book(NOW, TestData.BOOKING)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("getHoldRemaining() should count down to zero and never go negative")
    void givenReservation_whenGettingHoldRemaining_thenCountsDownToZero() {
        Rental rental = Rental.reserve(CAR, PERIOD, NOW);

        assertThat(rental.getHoldRemaining(NOW.plusMinutes(4))).contains(Duration.ofMinutes(6));
        assertThat(rental.getHoldRemaining(NOW.plusMinutes(15))).contains(Duration.ZERO);
    }

    @Test
    @DisplayName("cancel() should release a reservation; it can then neither be booked nor block the car")
    void givenReservation_whenCancelled_thenInactiveAndNotBookable() {
        Rental rental = Rental.reserve(CAR, PERIOD, NOW);

        rental.cancel(NOW.plusMinutes(2));

        assertThat(rental.getStatus()).isEqualTo(RentalStatus.CANCELLED);
        assertThat(rental.getCancelledAt()).isEqualTo(NOW.plusMinutes(2));
        assertThat(rental.getReservedUntil()).isNull();
        assertThat(rental.isActive(NOW.plusMinutes(3))).isFalse();
        assertThat(rental.isCancellable(NOW.plusMinutes(3))).isFalse();
        assertThatThrownBy(() -> rental.book(NOW.plusMinutes(3), TestData.BOOKING))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> rental.cancel(NOW.plusMinutes(3))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("a booking should be cancellable only before pick-up")
    void givenBooking_whenCancelling_thenAllowedOnlyBeforePickUp() {
        Rental rental = Rental.reserve(CAR, PERIOD, NOW);
        rental.book(NOW, TestData.BOOKING);

        assertThat(rental.isCancellable(PERIOD.start().minusMinutes(1))).isTrue();
        assertThat(rental.isCancellable(PERIOD.start())).isFalse();
        assertThatThrownBy(() -> rental.cancel(PERIOD.start())).isInstanceOf(IllegalStateException.class);

        rental.cancel(PERIOD.start().minusMinutes(1));
        assertThat(rental.getStatus()).isEqualTo(RentalStatus.CANCELLED);
        assertThat(rental.getCustomer()).isEqualTo(TestData.CUSTOMER);   // kept for the record
        assertThat(rental.isActive(PERIOD.start())).isFalse();
    }
}
