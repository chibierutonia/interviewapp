package com.interviewapp.server.service;

import com.interviewapp.server.TestData;
import com.interviewapp.server.dao.CarRepository;
import com.interviewapp.server.dao.RentalRepository;
import com.interviewapp.server.model.Car;
import com.interviewapp.server.model.CarType;
import com.interviewapp.server.model.Rental;
import com.interviewapp.server.model.RentalPeriod;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test: the fleet limit per car type holds at every moment (peak simultaneous
 * rentals, not just the total number of overlapping bookings) – sequentially and under concurrency.
 *
 * <p>Capacity is not a counter: each rental claims one specific car and a car's rentals never overlap,
 * so at any instant the rentals of a type cannot exceed the number of cars of that type.
 * Runs against the real H2 database with the seeded fleet and a fixed clock.
 */
@SpringBootTest
@Import(FleetCapacityTest.FixedClockConfig.class)
@DisplayName("Fleet capacity – Integration Tests")
class FleetCapacityTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 9, 0);
    private static final LocalDateTime DAY = LocalDateTime.of(2027, 3, 1, 10, 0);

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        @Primary
        Clock fixedClock() {
            ZoneId zone = ZoneId.systemDefault();
            return Clock.fixed(NOW.atZone(zone).toInstant(), zone);
        }
    }

    @Autowired
    private RentalService rentalService;

    @Autowired
    private CarService carService;

    @Autowired
    private CarRepository carRepository;

    @Autowired
    private RentalRepository rentalRepository;

    @AfterEach
    void cleanUp() {
        rentalRepository.deleteAll();
    }

    /** Reserves any free car of the type for the period, the way a customer would after searching. */
    private Rental reserveAny(CarType type, RentalPeriod period) {
        for (Car candidate : carService.findAvailableCars(period, type)) {
            try {
                return rentalService.reserve(candidate.getId(), period);
            } catch (CarUnavailableException lostRace) {
                // someone else took this car meanwhile – try the next one
            }
        }
        throw new CarUnavailableException("No " + type + " available for " + period);
    }

    /** The largest number of simultaneously active rentals of the type, sampled at every rental start. */
    private int peak(CarType type) {
        List<Rental> active = rentalRepository.findAll().stream()
                .filter(r -> r.getCar().getType() == type && r.isActive(NOW))
                .toList();
        // The count of simultaneous rentals only increases at a rental start, so sampling there finds the peak.
        return active.stream()
                .map(Rental::getStartDateTime)
                .mapToInt(at -> (int) active.stream()
                        .filter(r -> !r.getStartDateTime().isAfter(at) && r.getEndDateTime().isAfter(at))
                        .count())
                .max().orElse(0);
    }

    @Test
    @DisplayName("the seeded fleet should be 3 sedans, 4 SUVs and 5 vans")
    void givenSeededDatabase_whenCounted_thenFleetSizesMatch() {
        for (CarType type : CarType.values()) {
            assertThat(carRepository.countByType(type)).isEqualTo(type.getFleetSize());
        }
        assertThat(carRepository.count()).isEqualTo(12);
    }

    @Test
    @DisplayName("overlapping reservations of a type should succeed up to the fleet size, then be rejected")
    void givenFullyBookedType_whenOneMoreOverlapping_thenRejected() {
        for (CarType type : CarType.values()) {
            // Staggered periods [DAY+i, DAY+i+size): all of them contain the day starting at DAY+size-1.
            int size = type.getFleetSize();
            for (int i = 0; i < size; i++) {
                reserveAny(type, new RentalPeriod(DAY.plusDays(i), size));
            }

            assertThat(peak(type)).isEqualTo(size);
            RentalPeriod commonDay = new RentalPeriod(DAY.plusDays(size - 1), 1);
            assertThatThrownBy(() -> reserveAny(type, commonDay)).isInstanceOf(CarUnavailableException.class);
            // ...but the day before the first car's rental ends is not blocked for anyone
            // (the first period ends exactly where a later one could begin), only the tail beyond all of them is free.
            reserveAny(type, new RentalPeriod(DAY.plusDays(2L * size - 1), 1));
        }
    }

    @Test
    @DisplayName("a type that is full only in the middle of a long request should still reject it (peak, not total)")
    void givenPeakInsideRequestedPeriod_whenReserveLongerPeriod_thenRejected() {
        // Every SEDAN is busy for one day in the middle of the week; before and after, they are all free.
        for (int i = 0; i < CarType.SEDAN.getFleetSize(); i++) {
            reserveAny(CarType.SEDAN, new RentalPeriod(DAY.plusDays(3), 1));
        }

        // A 7-day request spanning that day overlaps only 3 rentals in total, yet cannot be served.
        assertThatThrownBy(() -> reserveAny(CarType.SEDAN, new RentalPeriod(DAY, 7)))
                .isInstanceOf(CarUnavailableException.class);
        // The free days either side are still bookable (adjacent: ends/starts exactly at the busy day's edge).
        reserveAny(CarType.SEDAN, new RentalPeriod(DAY, 3));
        reserveAny(CarType.SEDAN, new RentalPeriod(DAY.plusDays(4), 3));
    }

    @Test
    @DisplayName("back-to-back rentals of one car should never block each other, so a full type can be re-rented at the hand-over")
    void givenAdjacentPeriods_whenReserve_thenAllowedForEveryCar() {
        for (int i = 0; i < CarType.SUV.getFleetSize(); i++) {
            reserveAny(CarType.SUV, new RentalPeriod(DAY, 2));
        }
        // The whole SUV fleet is out [DAY, DAY+2d); each car can be taken again from exactly DAY+2d
        // and until exactly DAY.
        for (int i = 0; i < CarType.SUV.getFleetSize(); i++) {
            reserveAny(CarType.SUV, new RentalPeriod(DAY.plusDays(2), 2));
            reserveAny(CarType.SUV, new RentalPeriod(DAY.minusDays(1), 1));
        }

        assertThat(peak(CarType.SUV)).isEqualTo(CarType.SUV.getFleetSize());
        assertThat(rentalRepository.count()).isEqualTo(3L * CarType.SUV.getFleetSize());
    }

    @Test
    @DisplayName("expired holds, cancelled rentals and other types should not count against a type's capacity")
    void givenExpiredAndCancelledRentals_whenReserve_thenCapacityFree() {
        RentalPeriod period = new RentalPeriod(DAY, 2);
        List<Rental> sedans = new ArrayList<>();
        for (int i = 0; i < CarType.SEDAN.getFleetSize(); i++) {
            sedans.add(reserveAny(CarType.SEDAN, period));
        }
        reserveAny(CarType.VAN, period);   // other types have their own fleet
        assertThatThrownBy(() -> reserveAny(CarType.SEDAN, period)).isInstanceOf(CarUnavailableException.class);

        rentalService.cancel(sedans.get(0).getId());

        reserveAny(CarType.SEDAN, period);   // exactly one slot came free
        assertThatThrownBy(() -> reserveAny(CarType.SEDAN, period)).isInstanceOf(CarUnavailableException.class);
    }

    @Test
    @DisplayName("many customers racing for one type should get exactly fleet-size cars, never more")
    void givenMoreCustomersThanCars_whenReserveConcurrently_thenFleetNeverOverbooked() throws Exception {
        int customers = 20;
        for (CarType type : CarType.values()) {
            CountDownLatch go = new CountDownLatch(1);
            AtomicInteger succeeded = new AtomicInteger();
            AtomicInteger soldOut = new AtomicInteger();
            ExecutorService pool = Executors.newFixedThreadPool(customers);
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < customers; i++) {
                // Different but overlapping periods (all contain DAY + 2 days), so no two can share a car.
                RentalPeriod period = new RentalPeriod(DAY.plusDays(i % 3), 3);
                futures.add(pool.submit(() -> {
                    go.await();
                    try {
                        reserveAny(type, period);
                        succeeded.incrementAndGet();
                    } catch (CarUnavailableException e) {
                        soldOut.incrementAndGet();
                    }
                    return null;
                }));
            }
            go.countDown();
            for (Future<?> f : futures) {
                f.get(60, TimeUnit.SECONDS);
            }
            pool.shutdown();

            assertThat(succeeded.get()).as("successful reservations of %s", type).isEqualTo(type.getFleetSize());
            assertThat(soldOut.get()).isEqualTo(customers - type.getFleetSize());
            assertThat(peak(type)).isEqualTo(type.getFleetSize());
            rentalRepository.deleteAll();
        }
    }

    @Test
    @DisplayName("racing book() and cancel() calls should leave the rental in exactly one final state")
    void givenConcurrentBookAndCancel_whenRaced_thenOneWins() throws Exception {
        Long id = rentalService.reserve(carService.getAllCars().get(0).getId(), new RentalPeriod(DAY, 1)).getId();
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<Boolean> booked = pool.submit(() -> {
            go.await();
            try {
                rentalService.book(id, TestData.BOOKING);
                return true;
            } catch (InvalidRentalStateException e) {
                return false;
            }
        });
        Future<Boolean> cancelled = pool.submit(() -> {
            go.await();
            try {
                rentalService.cancel(id);
                return true;
            } catch (InvalidRentalStateException e) {
                return false;
            }
        });
        go.countDown();
        boolean bookWon = booked.get(30, TimeUnit.SECONDS);
        boolean cancelWon = cancelled.get(30, TimeUnit.SECONDS);
        pool.shutdown();

        // Either book then cancel (both succeed: a booking can be cancelled before pick-up),
        // or cancel then book (book is rejected). Never "booked" after a successful cancel.
        Rental finalState = rentalService.getRental(id);
        if (cancelWon) {
            assertThat(finalState.isCancelled()).isTrue();
        } else {
            assertThat(bookWon).isTrue();
            assertThat(finalState.isBooked()).isTrue();
        }
    }
}
