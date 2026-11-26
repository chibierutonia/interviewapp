package com.interviewapp.server.service;

/**
 * Thrown when a customer tries to book a reservation whose hold has expired.
 */
public class ReservationExpiredException extends RuntimeException {

    public ReservationExpiredException(String message) {
        super(message);
    }
}
