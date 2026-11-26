package com.interviewapp.server.endpoint.dto;

import com.interviewapp.server.model.BookingDetails;
import com.interviewapp.server.model.Customer;
import com.interviewapp.server.model.ExtraFeature;
import com.interviewapp.server.model.PaymentType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Set;

/**
 * Request body for booking (confirming) a reservation.
 *
 * @param name        customer's full name
 * @param phone       phone number: digits with optional leading "+", spaces, dashes, parentheses
 * @param email       e-mail address
 * @param paymentType SMILES or MONOPOLY_MONEY
 * @param extras      optional extras; may be omitted or empty
 */
public record BookingRequest(
        @NotBlank(message = "is required")
        @Size(max = 100, message = "must be at most 100 characters") String name,
        @NotBlank(message = "is required")
        @Pattern(regexp = PHONE_PATTERN, message = "must be a valid phone number") String phone,
        @NotBlank(message = "is required")
        @Email(message = "must be a valid email address")
        @Size(max = 254, message = "must be at most 254 characters") String email,
        @NotNull(message = "is required") PaymentType paymentType,
        Set<ExtraFeature> extras) {

    /** 6–20 characters: digits, spaces, dashes, parentheses, optional leading "+". */
    public static final String PHONE_PATTERN = "^\\+?[0-9 ()-]{6,20}$";

    public BookingDetails toBookingDetails() {
        return new BookingDetails(new Customer(name.trim(), phone.trim(), email.trim()), paymentType, extras);
    }
}
