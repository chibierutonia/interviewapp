package com.interviewapp.server.service;

import com.interviewapp.server.dao.CarRepository;
import com.interviewapp.server.dao.RentalRepository;
import com.interviewapp.server.model.Car;
import com.interviewapp.server.model.CarStatus;
import com.interviewapp.server.model.CarType;
import com.interviewapp.server.model.RentalPeriod;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Service layer - CarService.
 *
 * <p>Read-only queries over the fleet: listing cars, their current status,
 * and searching for cars available for a rental period.
 */
@Service
@Transactional(readOnly = true)
public class CarService {

    private final CarRepository carRepository;
    private final RentalRepository rentalRepository;
    private final Clock clock;

    public CarService(CarRepository carRepository, RentalRepository rentalRepository, Clock clock) {
        this.carRepository = carRepository;
        this.rentalRepository = rentalRepository;
        this.clock = clock;
    }

    /**
     * Retrieves all cars in the fleet.
     *
     * @return all cars, ordered by ID
     */
    public List<Car> getAllCars() {
        return carRepository.findAll(Sort.by("id"));
    }

    /**
     * Retrieves a single car.
     *
     * @param id the car ID
     * @return the car
     * @throws NotFoundException if no car with the given ID exists
     */
    public Car getCar(Long id) {
        return carRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Car with ID " + id + " not found."));
    }

    /**
     * Finds the cars that are free for the whole period.
     *
     * @param period  the requested rental period
     * @param carType the requested car type, or {@code null} for any type
     * @return the available cars, ordered by ID
     */
    public List<Car> findAvailableCars(RentalPeriod period, CarType carType) {
        return carRepository.findAvailable(carType, period.start(), period.end(), LocalDateTime.now(clock));
    }

    /**
     * Status of each car right now. Cars without an active rental in progress
     * are {@link CarStatus#AVAILABLE}.
     *
     * @return car ID → current status, for cars that are not available
     *         (absent IDs are available)
     */
    public Map<Long, CarStatus> getCurrentStatuses() {
        return rentalRepository.findActiveAt(LocalDateTime.now(clock)).stream()
                .collect(Collectors.toMap(r -> r.getCar().getId(), r -> r.getStatus().toCarStatus(), (a, b) -> a));
    }

    /**
     * Current status of one car.
     *
     * @param carId the car ID
     * @return the car's status right now
     */
    public CarStatus getCurrentStatus(Long carId) {
        return getCurrentStatuses().getOrDefault(carId, CarStatus.AVAILABLE);
    }
}
