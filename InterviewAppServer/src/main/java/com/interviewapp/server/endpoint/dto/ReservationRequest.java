package com.interviewapp.server.endpoint.dto;

import com.interviewapp.server.model.RentalPeriod;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * Request body for reserving a car.
 *
 * @param carId         the car to reserve
 * @param startDateTime rental start (local date/time, e.g. "2026-12-01T10:00")
 * @param days          rental duration in days
 */
public record ReservationRequest(
        @NotNull Long carId,
        @NotNull LocalDateTime startDateTime,
        @NotNull @Min(RentalPeriod.MIN_DAYS) @Max(RentalPeriod.MAX_DAYS) Integer days) {

    public RentalPeriod toPeriod() {
        return new RentalPeriod(startDateTime, days);
    }
}
