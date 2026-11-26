package com.interviewapp.server.endpoint.dto;

import com.interviewapp.server.model.Car;
import com.interviewapp.server.model.CarStatus;
import com.interviewapp.server.model.CarType;

/**
 * API representation of a car.
 *
 * @param status the car's status for the context of the request: right now
 *               for fleet listings, or for the requested period in searches
 */
public record CarResponse(Long id, CarType type, String licensePlate, CarStatus status) {

    public static CarResponse of(Car car, CarStatus status) {
        return new CarResponse(car.getId(), car.getType(), car.getLicensePlate(), status);
    }
}
