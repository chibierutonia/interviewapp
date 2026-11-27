package com.interviewapp.server.dao;

import com.interviewapp.server.model.Rental;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * DAO layer - RentalRepository.
 *
 * <p>A rental is <em>active</em> when it is BOOKED, or RESERVED with an
 * unexpired hold. Only active rentals block a car.
 */
@Repository
public interface RentalRepository extends JpaRepository<Rental, Long> {

    /**
     * The ID of the car a rental is for, without loading the rental itself
     * (so it can be loaded fresh after the car is locked).
     */
    @Query("select r.car.id from Rental r where r.id = :id")
    Optional<Long> findCarIdById(@Param("id") Long id);

    /**
     * Whether the car has an active rental overlapping [start, end).
     * Call with the car row locked to make the check-then-insert atomic.
     */
    @Query("""
            select count(r) > 0 from Rental r
            where r.car.id = :carId
              and r.startDateTime < :end
              and r.endDateTime > :start
              and (r.status = com.interviewapp.server.model.RentalStatus.BOOKED or r.reservedUntil > :now)
            """)
    boolean existsActiveOverlapping(@Param("carId") Long carId,
                                    @Param("start") LocalDateTime start,
                                    @Param("end") LocalDateTime end,
                                    @Param("now") LocalDateTime now);

    /**
     * Active rentals in progress at the given moment (one per car at most).
     */
    @Query("""
            select r from Rental r
            where r.startDateTime <= :at
              and r.endDateTime > :at
              and (r.status = com.interviewapp.server.model.RentalStatus.BOOKED or r.reservedUntil > :at)
            """)
    List<Rental> findActiveAt(@Param("at") LocalDateTime at);

    /**
     * Active rentals that have not ended yet (upcoming or in progress), soonest first.
     */
    @Query("""
            select r from Rental r
            where r.endDateTime > :now
              and (r.status = com.interviewapp.server.model.RentalStatus.BOOKED or r.reservedUntil > :now)
            order by r.startDateTime, r.id
            """)
    List<Rental> findActiveNotEnded(@Param("now") LocalDateTime now);

    /**
     * Deletes reservations whose hold expired at or before the given cut-off.
     *
     * @return the number of deleted reservations
     */
    @Modifying
    @Query("""
            delete from Rental r
            where r.status = com.interviewapp.server.model.RentalStatus.RESERVED
              and r.reservedUntil <= :cutoff
            """)
    int deleteReservationsExpiredBefore(@Param("cutoff") LocalDateTime cutoff);
}
