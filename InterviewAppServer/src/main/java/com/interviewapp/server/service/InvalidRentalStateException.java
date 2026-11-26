package com.interviewapp.server.service;

/**
 * Thrown when an operation is not allowed in the rental's current state,
 * e.g. booking a rental that is already booked or cancelled, or cancelling
 * a booking whose rental period has already started.
 */
public class InvalidRentalStateException extends RuntimeException {

    public InvalidRentalStateException(String message) {
        super(message);
    }
}
