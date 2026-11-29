package com.interviewapp.server.service;

import com.interviewapp.server.TestData;
import com.interviewapp.server.dao.CarRepository;
import com.interviewapp.server.dao.RentalRepository;
import com.interviewapp.server.model.Car;
import com.interviewapp.server.model.CarType;
import com.interviewapp.server.model.BookingDetails;
import com.interviewapp.server.model.ExtraFeature;
import com.interviewapp.server.model.PaymentType;
import com.interviewapp.server.model.Rental;
import com.interviewapp.server.model.RentalPeriod;
import com.interviewapp.server.model.RentalStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test: pessimistic locking prevents double-booking when many
 * customers try to reserve the same car for overlapping periods at once.
 *
 * <p>Runs against the real H2 database with the seeded fleet.
 */
@SpringBootTest
@DisplayName("RentalService – Concurrency Integration Tests")
class RentalConcurrencyTest {

    private static final int CUSTOMERS = 8;

    @Autowired
    private RentalService rentalService;

    @Autowired
    private CarRepository carRepository;

    @Autowired
    private RentalRepository rentalRepository;

    @AfterEach
    void cleanUp() {
        rentalRepository.deleteAll();
    }

    @Test
    @DisplayName("concurrent reserve() calls for overlapping periods of one car should let exactly one succeed")
    void givenConcurrentOverlappingReservations_whenReserve_thenExactlyOneSucceeds() throws Exception {
        // Arrange: every customer wants the same van, for periods that all overlap day 62
        Car van = carRepository.findAll().stream().filter(c -> c.getType() == CarType.VAN).findFirst().orElseThrow();
        LocalDateTime base = LocalDateTime.now().plusDays(60).withHour(10).withMinute(0).withSecond(0).withNano(0);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger unavailable = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(CUSTOMERS);
        List<Future<?>> futures = new ArrayList<>();

        // Act
        for (int i = 0; i < CUSTOMERS; i++) {
            RentalPeriod period = new RentalPeriod(base.plusDays(i % 3), 3);
            futures.add(pool.submit(() -> {
                start.await();
                try {
                    rentalService.reserve(van.getId(), period);
                } catch (CarUnavailableException e) {
                    unavailable.incrementAndGet();
                }
                return null;
            }));
        }
        start.countDown();
        for (Future<?> f : futures) {
            f.get(30, TimeUnit.SECONDS);
        }
        pool.shutdown();

        // Assert
        assertThat(rentalRepository.count()).isEqualTo(1);
        assertThat(unavailable.get()).isEqualTo(CUSTOMERS - 1);
    }

    @Test
    @DisplayName("non-overlapping reservations of one car should all succeed")
    void givenNonOverlappingPeriods_whenReserve_thenAllSucceed() {
        Car sedan = carRepository.findAll().stream().filter(c -> c.getType() == CarType.SEDAN).findFirst().orElseThrow();
        LocalDateTime base = LocalDateTime.now().plusDays(40).withHour(10).withMinute(0).withSecond(0).withNano(0);

        // Booked for days 0–1 within the next week; another customer takes days 2–4; a third, day 6.
        rentalService.book(rentalService.reserve(sedan.getId(), new RentalPeriod(base, 2)).getId(), TestData.BOOKING);
        rentalService.reserve(sedan.getId(), new RentalPeriod(base.plusDays(2), 3));
        rentalService.reserve(sedan.getId(), new RentalPeriod(base.plusDays(6), 1));

        assertThat(rentalRepository.count()).isEqualTo(3);
    }

    @Test
    @DisplayName("concurrent book() calls for one reservation should let exactly one succeed")
    void givenConcurrentBookingsOfOneReservation_whenBook_thenExactlyOneSucceeds() throws Exception {
        // Arrange
        Car suv = carRepository.findAll().stream().filter(c -> c.getType() == CarType.SUV).findFirst().orElseThrow();
        LocalDateTime base = LocalDateTime.now().plusDays(80).withHour(10).withMinute(0).withSecond(0).withNano(0);
        Long rentalId = rentalService.reserve(suv.getId(), new RentalPeriod(base, 2)).getId();
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger alreadyBooked = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(CUSTOMERS);
        List<Future<?>> futures = new ArrayList<>();

        // Act
        for (int i = 0; i < CUSTOMERS; i++) {
            futures.add(pool.submit(() -> {
                start.await();
                try {
                    rentalService.book(rentalId, TestData.BOOKING);
                } catch (InvalidRentalStateException e) {
                    alreadyBooked.incrementAndGet();
                }
                return null;
            }));
        }
        start.countDown();
        for (Future<?> f : futures) {
            f.get(30, TimeUnit.SECONDS);
        }
        pool.shutdown();

        // Assert
        assertThat(alreadyBooked.get()).isEqualTo(CUSTOMERS - 1);
    }

    @Test
    @DisplayName("a booking should persist the customer, payment type and extras")
    void givenBooking_whenReloaded_thenDetailsPersisted() {
        Car van = carRepository.findAll().stream().filter(c -> c.getType() == CarType.VAN).findFirst().orElseThrow();
        LocalDateTime base = LocalDateTime.now().plusDays(90).withHour(10).withMinute(0).withSecond(0).withNano(0);
        BookingDetails details = new BookingDetails(TestData.CUSTOMER, PaymentType.MONOPOLY_MONEY,
                Set.of(ExtraFeature.WASH_AFTER_USE, ExtraFeature.CHRISTMAS_LIGHTS));

        Long rentalId = rentalService.reserve(van.getId(), new RentalPeriod(base, 4)).getId();
        rentalService.book(rentalId, details);
        Rental reloaded = rentalService.getRental(rentalId);

        assertThat(reloaded.getStatus()).isEqualTo(RentalStatus.BOOKED);
        assertThat(reloaded.getCustomer()).isEqualTo(TestData.CUSTOMER);
        assertThat(reloaded.getPaymentType()).isEqualTo(PaymentType.MONOPOLY_MONEY);
        assertThat(reloaded.getExtras()).containsExactlyInAnyOrder(ExtraFeature.WASH_AFTER_USE, ExtraFeature.CHRISTMAS_LIGHTS);
    }

    @Test
    @DisplayName("cancel() of a reservation or a booking should make the car available again for the period")
    void givenReservationAndBooking_whenCancelled_thenCarAvailableAgain() {
        Car van = carRepository.findAll().stream().filter(c -> c.getType() == CarType.VAN).findFirst().orElseThrow();
        RentalPeriod period = new RentalPeriod(
                LocalDateTime.now().plusDays(100).withHour(10).withMinute(0).withSecond(0).withNano(0), 1);

        // Reservation cancelled → the car can be reserved again and booked
        Long reservationId = rentalService.reserve(van.getId(), period).getId();
        rentalService.cancel(reservationId);
        Long bookingId = rentalService.reserve(van.getId(), period).getId(); // would throw if still held
        rentalService.book(bookingId, TestData.BOOKING);

        // Booking cancelled → the car can be reserved again
        rentalService.cancel(bookingId);
        rentalService.reserve(van.getId(), period); // would throw if still booked

        // Cancelled rentals are kept for the record
        assertThat(rentalRepository.findAll()).extracting(Rental::getStatus)
                .containsExactlyInAnyOrder(RentalStatus.CANCELLED, RentalStatus.CANCELLED, RentalStatus.RESERVED);
        assertThat(rentalService.getRental(bookingId).getCustomer()).isEqualTo(TestData.CUSTOMER);
    }
}
