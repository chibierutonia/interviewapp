package com.interviewapp.server.model;

import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Value object: a rental time span – a start date/time plus a whole number of
 * days. The end is exclusive and falls on the same time of day, so a rental
 * ending at 10:00 does not overlap one starting at 10:00.
 */
public record RentalPeriod(LocalDateTime start, int days) {

    public static final int MIN_DAYS = 1;
    public static final int MAX_DAYS = 30;

    public RentalPeriod {
        Objects.requireNonNull(start, "Rental start must not be null.");
        if (days < MIN_DAYS || days > MAX_DAYS) {
            throw new IllegalArgumentException(
                    "Rental duration must be between " + MIN_DAYS + " and " + MAX_DAYS + " days, was " + days + ".");
        }
        try {
            start.plusDays(days);
        } catch (DateTimeException e) {
            throw new IllegalArgumentException("Rental start " + start + " is out of range.", e);
        }
    }

    /** End of the rental (exclusive). */
    public LocalDateTime end() {
        return start.plusDays(days);
    }

    /** Whether this period overlaps the half-open interval [otherStart, otherEnd). */
    public boolean overlaps(LocalDateTime otherStart, LocalDateTime otherEnd) {
        return start.isBefore(otherEnd) && otherStart.isBefore(end());
    }
}
