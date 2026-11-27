package com.interviewapp.server.service;

import com.interviewapp.server.dao.CarRepository;
import com.interviewapp.server.dao.RentalRepository;
import com.interviewapp.server.model.BookingDetails;
import com.interviewapp.server.model.Car;
import com.interviewapp.server.model.Rental;
import com.interviewapp.server.model.RentalPeriod;
import com.interviewapp.server.model.RentalStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Service layer - RentalService.
 *
 * <p>Reserves and books cars. Every write first locks the car row
 * (pessimistic write lock), so concurrent requests for the same car run one
 * after another and the "no overlapping active rental" check cannot race with
 * another insert. Requests for different cars do not block each other.
 */
@Service
@Transactional
public class RentalService {

    private static final Logger log = LoggerFactory.getLogger(RentalService.class);

    /**
     * Expired reservations are only deleted after this extra delay, so the
     * cleanup never competes with a booking that started just before expiry.
     * (Expired reservations are ignored by all queries in the meantime.)
     */
    static final Duration CLEANUP_GRACE = Duration.ofMinutes(1);

    private final CarRepository carRepository;
    private final RentalRepository rentalRepository;
    private final Clock clock;

    public RentalService(CarRepository carRepository, RentalRepository rentalRepository, Clock clock) {
        this.carRepository = carRepository;
        this.rentalRepository = rentalRepository;
        this.clock = clock;
    }

    /**
     * Reserves a car for the period. The reservation holds the car for
     * {@link Rental#RESERVATION_HOLD} and must be booked within that time.
     *
     * @param carId  the car to reserve
     * @param period the rental period
     * @return the new reservation
     * @throws IllegalArgumentException if the period starts in the past
     * @throws NotFoundException        if the car does not exist
     * @throws CarUnavailableException  if an active rental overlaps the period
     */
    public Rental reserve(Long carId, RentalPeriod period) {
        LocalDateTime now = LocalDateTime.now(clock);
        if (period.start().isBefore(now)) {
            throw new IllegalArgumentException("Rental start " + period.start() + " is in the past.");
        }

        Car car = lockCar(carId);
        if (rentalRepository.existsActiveOverlapping(carId, period.start(), period.end(), now)) {
            throw new CarUnavailableException(
                    "Car " + car.getLicensePlate() + " is not available from " + period.start() + " to " + period.end() + ".");
        }

        Rental rental = rentalRepository.save(Rental.reserve(car, period, now));
        log.info("Reserved {}", rental);
        return rental;
    }

    /**
     * Confirms a reservation, turning it into a booking.
     *
     * @param rentalId the reservation to confirm
     * @param details  the customer's contact details, payment type and extras
     * @return the booked rental
     * @throws NotFoundException           if the rental does not exist
     * @throws InvalidRentalStateException if the rental is already booked or cancelled
     * @throws ReservationExpiredException if the reservation hold has expired
     */
    public Rental book(Long rentalId, BookingDetails details) {
        Rental rental = lockCarAndLoadRental(rentalId);
        if (rental.getStatus() != RentalStatus.RESERVED) {
            throw new InvalidRentalStateException(
                    "Rental " + rentalId + " is already " + rental.getStatus().name().toLowerCase() + ".");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (rental.isExpired(now)) {
            throw new ReservationExpiredException(
                    "Reservation " + rentalId + " expired at " + rental.getReservedUntil() + ". Please search again.");
        }
        rental.book(now, details);
        log.info("Booked {}", rental);
        return rental;
    }

    /**
     * Cancels a reservation or a booking, making the car available again for
     * the period immediately. The rental is kept with status CANCELLED.
     * Reservations can always be cancelled; bookings only before pick-up.
     *
     * @param rentalId the rental to cancel
     * @return the cancelled rental
     * @throws NotFoundException           if the rental does not exist
     * @throws InvalidRentalStateException if it is already cancelled, or a booking that has already started
     */
    public Rental cancel(Long rentalId) {
        Rental rental = lockCarAndLoadRental(rentalId);
        LocalDateTime now = LocalDateTime.now(clock);
        if (rental.isCancelled()) {
            throw new InvalidRentalStateException("Rental " + rentalId + " is already cancelled.");
        }
        if (!rental.isCancellable(now)) {
            throw new InvalidRentalStateException(
                    "Booking " + rentalId + " started at " + rental.getStartDateTime() + " and can no longer be cancelled.");
        }
        rental.cancel(now);
        log.info("Cancelled {}", rental);
        return rental;
    }

    /**
     * Retrieves a rental.
     *
     * @param rentalId the rental ID
     * @return the rental
     * @throws NotFoundException if the rental does not exist
     */
    @Transactional(readOnly = true)
    public Rental getRental(Long rentalId) {
        return findRental(rentalId);
    }

    /**
     * Lists current reservations (unexpired holds) and bookings that have not
     * ended yet, soonest first. Cancelled rentals and expired holds are excluded.
     *
     * @return the active rentals
     */
    @Transactional(readOnly = true)
    public List<Rental> getActiveRentals() {
        return rentalRepository.findActiveNotEnded(LocalDateTime.now(clock));
    }

    /**
     * Periodically deletes expired reservations.
     *
     * @return the number of deleted reservations
     */
    @Scheduled(fixedDelayString = "PT1M")
    public int releaseExpiredReservations() {
        int deleted = rentalRepository.deleteReservationsExpiredBefore(LocalDateTime.now(clock).minus(CLEANUP_GRACE));
        if (deleted > 0) {
            log.info("Released {} expired reservation(s).", deleted);
        }
        return deleted;
    }

    // ----------------------------------------------------------------
    // Helpers
    // ----------------------------------------------------------------

    private Car lockCar(Long carId) {
        return carRepository.findByIdForUpdate(carId)
                .orElseThrow(() -> new NotFoundException("Car with ID " + carId + " not found."));
    }

    /**
     * Locks the rental's car, then loads the rental. Loading only after the
     * lock is held guarantees we see the latest committed state (e.g. a
     * concurrent booking of the same reservation), and serialises with
     * reservations of the same car: once a hold has expired another customer
     * may claim the period, so the expiry check and the change must happen
     * under the same lock.
     */
    private Rental lockCarAndLoadRental(Long rentalId) {
        Long carId = rentalRepository.findCarIdById(rentalId)
                .orElseThrow(() -> new NotFoundException("Rental with ID " + rentalId + " not found."));
        lockCar(carId);
        return findRental(rentalId);
    }

    private Rental findRental(Long rentalId) {
        return rentalRepository.findById(rentalId)
                .orElseThrow(() -> new NotFoundException("Rental with ID " + rentalId + " not found."));
    }
}
