package com.interviewapp.server.endpoint;

import com.interviewapp.server.endpoint.dto.BookingRequest;
import com.interviewapp.server.endpoint.dto.RentalResponse;
import com.interviewapp.server.endpoint.dto.ReservationRequest;
import com.interviewapp.server.model.Rental;
import com.interviewapp.server.service.RentalService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Endpoint (Controller) layer - RentalController.
 *
 * <ul>
 *   <li>GET    /api/rentals            – Current reservations and bookings that have not ended</li>
 *   <li>POST   /api/rentals            – Reserve a car (10-minute hold)</li>
 *   <li>GET    /api/rentals/{id}       – Retrieve a rental</li>
 *   <li>POST   /api/rentals/{id}/book    – Book a reservation with customer details</li>
 *   <li>POST   /api/rentals/{id}/cancel  – Cancel a reservation, or a booking before pick-up</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/rentals")
@CrossOrigin(origins = "http://localhost:4200")   // Allow Angular dev server
public class RentalController {

    private final RentalService rentalService;
    private final Clock clock;

    public RentalController(RentalService rentalService, Clock clock) {
        this.rentalService = rentalService;
        this.clock = clock;
    }

    /**
     * Lists current reservations and bookings that have not ended yet, soonest first.
     *
     * @return 200 OK with the active rentals (possibly empty)
     */
    @GetMapping
    public List<RentalResponse> getActiveRentals() {
        LocalDateTime now = LocalDateTime.now(clock);
        return rentalService.getActiveRentals().stream()
                .map(rental -> RentalResponse.of(rental, now))
                .toList();
    }

    /**
     * Reserves a car for a period.
     *
     * @param request the car and period
     * @return 201 Created with the reservation, 404 if the car does not exist,
     *         409 Conflict if the car is not available for the period
     */
    @PostMapping
    public ResponseEntity<RentalResponse> reserve(@Valid @RequestBody ReservationRequest request) {
        Rental rental = rentalService.reserve(request.carId(), request.toPeriod());
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(rental));
    }

    /**
     * Retrieves a rental.
     *
     * @param id the rental ID
     * @return 200 OK with the rental, or 404 Not Found
     */
    @GetMapping("/{id}")
    public ResponseEntity<RentalResponse> getRental(@PathVariable("id") Long id) {
        return ResponseEntity.ok(toResponse(rentalService.getRental(id)));
    }

    /**
     * Books a reservation with the customer's details.
     *
     * @param id      the rental ID
     * @param request contact details, payment type and extras
     * @return 200 OK with the booking, 400 for invalid details, 404 if the rental
     *         does not exist, 409 Conflict if it has expired or is already booked
     */
    @PostMapping("/{id}/book")
    public ResponseEntity<RentalResponse> book(@PathVariable("id") Long id,
                                               @Valid @RequestBody BookingRequest request) {
        return ResponseEntity.ok(toResponse(rentalService.book(id, request.toBookingDetails())));
    }

    /**
     * Cancels a reservation or booking so the car becomes available again.
     * The rental is kept with status CANCELLED.
     *
     * @param id the rental ID
     * @return 200 OK with the cancelled rental, 404 if it does not exist,
     *         409 Conflict if it is already cancelled or the booked rental has started
     */
    @PostMapping("/{id}/cancel")
    public ResponseEntity<RentalResponse> cancel(@PathVariable("id") Long id) {
        return ResponseEntity.ok(toResponse(rentalService.cancel(id)));
    }

    private RentalResponse toResponse(Rental rental) {
        return RentalResponse.of(rental, LocalDateTime.now(clock));
    }
}
