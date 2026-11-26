package com.interviewapp.server.dao;

import com.interviewapp.server.model.Car;
import com.interviewapp.server.model.CarType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * DAO layer - CarRepository.
 *
 * <p>Besides the inherited CRUD operations, provides the availability search
 * and a pessimistically locked lookup used to serialise rental writes per car.
 */
@Repository
public interface CarRepository extends JpaRepository<Car, Long> {

    /**
     * Loads a car and locks its row ({@code SELECT ... FOR UPDATE}) until the
     * current transaction ends. Concurrent transactions locking the same car
     * wait (up to the database lock timeout), so at most one of them at a time
     * can check and change that car's rentals.
     *
     * @param id the car ID
     * @return the locked car, or empty if it does not exist
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Car c where c.id = :id")
    Optional<Car> findByIdForUpdate(@Param("id") Long id);

    /**
     * Finds the cars that have no active rental overlapping [start, end).
     * A rental is active when it is BOOKED, or RESERVED with an unexpired hold
     * (only reservations have a {@code reservedUntil}).
     *
     * @param type  the car type to restrict to, or {@code null} for any type
     * @param start start of the requested period (inclusive)
     * @param end   end of the requested period (exclusive)
     * @param now   the current time, used to ignore expired reservations
     * @return the available cars, ordered by ID
     */
    @Query("""
            select c from Car c
            where (:type is null or c.type = :type)
              and not exists (
                  select r.id from Rental r
                  where r.car = c
                    and r.startDateTime < :end
                    and r.endDateTime > :start
                    and (r.status = com.interviewapp.server.model.RentalStatus.BOOKED or r.reservedUntil > :now)
              )
            order by c.id
            """)
    List<Car> findAvailable(@Param("type") CarType type,
                            @Param("start") LocalDateTime start,
                            @Param("end") LocalDateTime end,
                            @Param("now") LocalDateTime now);

    /**
     * Counts the cars of a given type.
     *
     * @param type the car type
     * @return the number of cars of that type
     */
    long countByType(CarType type);
}
