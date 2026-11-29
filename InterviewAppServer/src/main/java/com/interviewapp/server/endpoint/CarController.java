package com.interviewapp.server.endpoint;

import com.interviewapp.server.endpoint.dto.CarResponse;
import com.interviewapp.server.model.CarStatus;
import com.interviewapp.server.model.CarType;
import com.interviewapp.server.model.RentalPeriod;
import com.interviewapp.server.service.CarService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Endpoint (Controller) layer - CarController.
 *
 * <p>Exposes the (read-only) rental fleet. The fleet is fixed – 3 sedans,
 * 4 SUVs and 5 vans – so there are no create/update/delete endpoints.
 *
 * <ul>
 *   <li>GET /api/cars                  – All cars with their current status</li>
 *   <li>GET /api/cars/{id}             – A single car with its current status</li>
 *   <li>GET /api/cars/available?startDateTime=…&amp;days=…[&amp;type=…]
 *       – Cars free for the whole requested period</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/cars")
@CrossOrigin(origins = "http://localhost:4200")   // Allow Angular dev server
public class CarController {

    private final CarService carService;

    public CarController(CarService carService) {
        this.carService = carService;
    }

    // ----------------------------------------------------------------
    // GET /api/cars  –  Read All
    // ----------------------------------------------------------------

    /**
     * Retrieves all cars with their current status.
     *
     * @return 200 OK with the list of cars
     */
    @GetMapping
    public ResponseEntity<List<CarResponse>> getAllCars() {
        Map<Long, CarStatus> statuses = carService.getCurrentStatuses();
        List<CarResponse> cars = carService.getAllCars().stream()
                .map(car -> CarResponse.of(car, statuses.getOrDefault(car.getId(), CarStatus.AVAILABLE)))
                .toList();
        return ResponseEntity.ok(cars);
    }

    // ----------------------------------------------------------------
    // GET /api/cars/{id}  –  Read One
    // ----------------------------------------------------------------

    /**
     * Retrieves a single car with its current status.
     *
     * @param id the car ID (path variable)
     * @return 200 OK with the car, or 404 Not Found
     */
    @GetMapping("/{id}")
    public ResponseEntity<CarResponse> getCarById(@PathVariable("id") Long id) {
        return ResponseEntity.ok(CarResponse.of(carService.getCar(id), carService.getCurrentStatus(id)));
    }

    // ----------------------------------------------------------------
    // GET /api/cars/available  –  Search
    // ----------------------------------------------------------------

    /**
     * Searches for cars that are free for the whole requested period.
     *
     * @param startDateTime rental start, local date/time (e.g. 2026-12-01T10:00)
     * @param days          rental duration in days (1–30)
     * @param type          optional car type; omit for any type
     * @return 200 OK with the available cars, or 400 Bad Request for invalid parameters
     */
    @GetMapping("/available")
    public ResponseEntity<List<CarResponse>> searchAvailableCars(
            @RequestParam("startDateTime") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDateTime,
            @RequestParam("days") int days,
            @RequestParam(name = "type", required = false) CarType type) {
        RentalPeriod period = new RentalPeriod(startDateTime, days);
        List<CarResponse> cars = carService.findAvailableCars(period, type).stream()
                .map(car -> CarResponse.of(car, CarStatus.AVAILABLE))
                .toList();
        return ResponseEntity.ok(cars);
    }
}
