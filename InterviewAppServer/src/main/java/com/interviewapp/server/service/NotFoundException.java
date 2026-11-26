package com.interviewapp.server.service;

/**
 * Thrown when a requested resource (car, rental) does not exist.
 */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
