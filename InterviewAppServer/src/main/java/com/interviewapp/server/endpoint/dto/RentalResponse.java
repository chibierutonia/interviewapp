package com.interviewapp.server.endpoint.dto;

import com.interviewapp.server.model.Customer;
import com.interviewapp.server.model.ExtraFeature;
import com.interviewapp.server.model.PaymentType;
import com.interviewapp.server.model.Rental;
import com.interviewapp.server.model.RentalStatus;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * API representation of a rental (reservation, booking or cancelled rental).
 *
 * @param reservedUntil           when the reservation hold expires; {@code null} unless RESERVED
 * @param holdSecondsRemaining    seconds left on the hold, measured by the server clock
 *                                (so clients need not trust their own clock); {@code null} unless RESERVED
 * @param cancellable             whether it can be cancelled now (reservations: always; bookings: before pick-up)
 * @param cancelledAt             when it was cancelled; {@code null} unless CANCELLED
 * @param customer                contact details; {@code null} until booked
 * @param paymentType             {@code null} until booked
 * @param extras                  chosen extras, sorted; empty until booked
 */
public record RentalResponse(
        Long id,
        CarResponse car,
        LocalDateTime startDateTime,
        LocalDateTime endDateTime,
        int days,
        RentalStatus status,
        LocalDateTime reservedUntil,
        Long holdSecondsRemaining,
        boolean cancellable,
        LocalDateTime cancelledAt,
        Customer customer,
        PaymentType paymentType,
        List<ExtraFeature> extras) {

    public static RentalResponse of(Rental rental, LocalDateTime now) {
        return new RentalResponse(
                rental.getId(),
                CarResponse.of(rental.getCar(), rental.getStatus().toCarStatus()),
                rental.getStartDateTime(),
                rental.getEndDateTime(),
                rental.getPeriod().days(),
                rental.getStatus(),
                rental.getReservedUntil(),
                rental.getHoldRemaining(now).map(Duration::toSeconds).orElse(null),
                rental.isCancellable(now),
                rental.getCancelledAt(),
                rental.getCustomer(),
                rental.getPaymentType(),
                rental.getExtras().stream().sorted().toList());
    }
}
