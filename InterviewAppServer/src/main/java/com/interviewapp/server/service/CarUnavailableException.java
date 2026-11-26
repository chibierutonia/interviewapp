package com.interviewapp.server.service;

/**
 * Thrown when a car cannot be reserved because another active rental
 * overlaps the requested period.
 */
public class CarUnavailableException extends RuntimeException {

    public CarUnavailableException(String message) {
        super(message);
    }
}
