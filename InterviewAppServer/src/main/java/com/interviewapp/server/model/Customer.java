package com.interviewapp.server.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.util.Objects;

/**
 * Value object: the contact details of the customer who booked a rental.
 * Stored as columns of the {@code rentals} table.
 */
@Embeddable
public record Customer(
        @Column(name = "customer_name", length = 100) String name,
        @Column(name = "customer_phone", length = 30) String phone,
        @Column(name = "customer_email", length = 254) String email) {

    public Customer {
        Objects.requireNonNull(name, "Customer name must not be null.");
        Objects.requireNonNull(phone, "Customer phone must not be null.");
        Objects.requireNonNull(email, "Customer email must not be null.");
    }
}
