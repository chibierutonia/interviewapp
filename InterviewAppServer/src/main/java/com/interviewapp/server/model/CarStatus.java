package com.interviewapp.server.model;

/**
 * The status of a car for a given moment or period.
 *
 * <p>Not stored on the car itself: it is derived from the {@link Rental}s
 * overlapping the moment/period in question, so a car can be BOOKED today
 * and AVAILABLE next week.
 */
public enum CarStatus {

    /** No active rental – the car is free. */
    AVAILABLE,

    /** A customer is holding the car while deciding (expires after {@link Rental#RESERVATION_HOLD}). */
    RESERVED,

    /** The car is taken. */
    BOOKED
}
