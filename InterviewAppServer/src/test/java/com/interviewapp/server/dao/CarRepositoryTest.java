package com.interviewapp.server.dao;

import com.interviewapp.server.TestData;
import com.interviewapp.server.model.Car;
import com.interviewapp.server.model.CarType;
import com.interviewapp.server.model.Rental;
import com.interviewapp.server.model.RentalPeriod;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit test for {@link CarRepository} and {@link RentalRepository} queries (DAO layer).
 *
 * <p>Uses {@code @DataJpaTest} with an embedded H2 database created from
 * {@code schema.sql}; the data seeder does not run.
 */
@DataJpaTest
@DisplayName("CarRepository – DAO Layer Tests")
class CarRepositoryTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 9, 0);
    private static final LocalDateTime DAY_1 = LocalDateTime.of(2026, 12, 2, 10, 0);

    @Autowired
    private TestEntityManager em;

    @Autowired
    private CarRepository carRepository;

    @Autowired
    private RentalRepository rentalRepository;

    private Car sedan;
    private Car suv;

    @BeforeEach
    void setUp() {
        sedan = em.persist(new Car(CarType.SEDAN, "SED-001"));
        suv = em.persist(new Car(CarType.SUV, "SUV-001"));
    }

    private void book(Car car, LocalDateTime start, int days) {
        Rental rental = Rental.reserve(car, new RentalPeriod(start, days), NOW);
        rental.book(NOW, TestData.BOOKING);
        em.persist(rental);
    }

    private List<Car> available(CarType type, LocalDateTime start, int days) {
        RentalPeriod period = new RentalPeriod(start, days);
        return carRepository.findAvailable(type, period.start(), period.end(), NOW);
    }

    @Test
    @DisplayName("findAvailable() should exclude a car booked in an overlapping period and keep it for a later one")
    void givenBookedCar_whenSearching_thenExcludedOnlyForOverlappingPeriods() {
        // Arrange: sedan booked for days 1–2 (ends day 3 at 10:00)
        book(sedan, DAY_1, 2);

        // Act & Assert
        assertThat(available(null, DAY_1.plusDays(1), 3)).containsExactly(suv);       // overlaps day 2
        assertThat(available(null, DAY_1.minusDays(1), 1)).containsExactly(sedan, suv); // ends when booking starts
        assertThat(available(null, DAY_1.plusDays(2), 3)).containsExactly(sedan, suv);  // starts when booking ends
    }

    @Test
    @DisplayName("findAvailable() should treat active reservations as taken and expired ones as free")
    void givenReservations_whenSearching_thenOnlyUnexpiredOnesBlock() {
        // Arrange: sedan reserved now (hold active); SUV reserved 11 minutes ago (hold expired)
        em.persist(Rental.reserve(sedan, new RentalPeriod(DAY_1, 1), NOW));
        em.persist(Rental.reserve(suv, new RentalPeriod(DAY_1, 1), NOW.minusMinutes(11)));

        // Act
        List<Car> result = available(null, DAY_1, 1);

        // Assert
        assertThat(result).containsExactly(suv);
    }

    @Test
    @DisplayName("findAvailable() should ignore cancelled reservations and bookings")
    void givenCancelledRentals_whenSearching_thenCarsAvailable() {
        // Arrange: a cancelled booking for the sedan and a cancelled reservation for the SUV
        Rental booking = Rental.reserve(sedan, new RentalPeriod(DAY_1, 2), NOW);
        booking.book(NOW, TestData.BOOKING);
        booking.cancel(NOW);
        em.persist(booking);
        Rental reservation = Rental.reserve(suv, new RentalPeriod(DAY_1, 2), NOW);
        reservation.cancel(NOW);
        em.persist(reservation);

        // Act & Assert
        assertThat(available(null, DAY_1, 1)).containsExactly(sedan, suv);
    }

    @Test
    @DisplayName("findAvailable() should filter by car type when one is given")
    void givenTypeFilter_whenSearching_thenOnlyThatTypeReturned() {
        assertThat(available(CarType.SUV, DAY_1, 1)).containsExactly(suv);
        assertThat(available(CarType.VAN, DAY_1, 1)).isEmpty();
    }

    @Test
    @DisplayName("findActiveNotEnded() should list unexpired reservations and unfinished bookings, soonest first")
    void givenMixedRentals_whenListingActive_thenOnlyCurrentOnesReturned() {
        // Arrange
        Rental laterReservation = em.persist(Rental.reserve(suv, new RentalPeriod(DAY_1.plusDays(3), 1), NOW));
        Rental inProgress = Rental.reserve(sedan, new RentalPeriod(NOW.minusDays(1), 2), NOW.minusDays(2));
        inProgress.book(NOW.minusDays(2), TestData.BOOKING);
        em.persist(inProgress);                                                                  // started, not ended
        em.persist(Rental.reserve(suv, new RentalPeriod(DAY_1, 1), NOW.minusMinutes(11)));        // hold expired
        Rental cancelled = Rental.reserve(sedan, new RentalPeriod(DAY_1, 1), NOW);
        cancelled.cancel(NOW);
        em.persist(cancelled);                                                                   // cancelled
        Rental finished = Rental.reserve(sedan, new RentalPeriod(NOW.minusDays(3), 1), NOW.minusDays(4));
        finished.book(NOW.minusDays(4), TestData.BOOKING);
        em.persist(finished);                                                                    // already ended

        // Act
        List<Rental> result = rentalRepository.findActiveNotEnded(NOW);

        // Assert
        assertThat(result).containsExactly(inProgress, laterReservation);
    }

    @Test
    @DisplayName("deleteReservationsExpiredBefore() should delete only expired reservations")
    void givenMixedRentals_whenCleaningUp_thenOnlyExpiredReservationsDeleted() {
        // Arrange
        em.persist(Rental.reserve(sedan, new RentalPeriod(DAY_1, 1), NOW.minusMinutes(30))); // expired
        em.persist(Rental.reserve(suv, new RentalPeriod(DAY_1, 1), NOW));                    // active
        book(sedan, DAY_1.plusDays(5), 1);                                                    // booked

        // Act
        int deleted = rentalRepository.deleteReservationsExpiredBefore(NOW);

        // Assert
        assertThat(deleted).isEqualTo(1);
        assertThat(rentalRepository.count()).isEqualTo(2);
    }
}
