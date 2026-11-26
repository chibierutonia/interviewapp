package com.interviewapp.server.model;

import java.util.Objects;
import java.util.Set;

/**
 * Value object: what a customer provides to turn a reservation into a booking.
 *
 * @param customer    contact details
 * @param paymentType how the customer pays
 * @param extras      optional extras (may be empty)
 */
public record BookingDetails(Customer customer, PaymentType paymentType, Set<ExtraFeature> extras) {

    public BookingDetails {
        Objects.requireNonNull(customer, "Customer must not be null.");
        Objects.requireNonNull(paymentType, "Payment type must not be null.");
        extras = extras == null ? Set.of() : Set.copyOf(extras);
    }
}
