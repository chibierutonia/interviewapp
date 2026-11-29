package com.interviewapp.server.endpoint;

import com.interviewapp.server.TestData;
import com.interviewapp.server.endpoint.dto.BookingRequest;
import com.interviewapp.server.model.BookingDetails;
import com.interviewapp.server.model.Car;
import com.interviewapp.server.model.CarType;
import com.interviewapp.server.model.Customer;
import com.interviewapp.server.model.ExtraFeature;
import com.interviewapp.server.model.PaymentType;
import com.interviewapp.server.model.Rental;
import com.interviewapp.server.model.RentalPeriod;
import com.interviewapp.server.service.CarUnavailableException;
import com.interviewapp.server.service.InvalidRentalStateException;
import com.interviewapp.server.service.RentalService;
import com.interviewapp.server.service.ReservationExpiredException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Unit test for {@link RentalController} (endpoint layer).
 *
 * <p>Uses a fixed {@link Clock} so the reported hold time is deterministic.
 */
@WebMvcTest(RentalController.class)
@Import(RentalControllerTest.FixedClockConfig.class)
@DisplayName("RentalController – Endpoint Layer Tests")
class RentalControllerTest {

    /** "Now" as seen by the controller. */
    static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 30, 12, 0);

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        Clock clock() {
            ZoneId zone = ZoneId.systemDefault();
            return Clock.fixed(NOW.atZone(zone).toInstant(), zone);
        }
    }

    private static final String RESERVE_BODY = """
            {"carId": 1, "startDateTime": "2026-12-01T10:00", "days": 2}
            """;

    private static final String BOOK_BODY = """
            {"name": "Jane Doe", "phone": "+48 123 456 789", "email": "jane@example.com",
             "paymentType": "MONOPOLY_MONEY", "extras": ["CHRISTMAS_LIGHTS", "WASH_AFTER_USE"]}
            """;

    private static final RentalPeriod PERIOD = new RentalPeriod(LocalDateTime.of(2026, 12, 1, 10, 0), 2);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RentalService rentalService;

    private Car car;

    @BeforeEach
    void setUp() {
        car = new Car(CarType.SEDAN, "SED-001");
        ReflectionTestUtils.setField(car, "id", 1L);
    }

    /** A reservation with ID 42, made 3 minutes before {@link #NOW}. */
    private Rental reservation() {
        Rental rental = Rental.reserve(car, PERIOD, NOW.minusMinutes(3));
        ReflectionTestUtils.setField(rental, "id", 42L);
        return rental;
    }

    @Test
    @DisplayName("POST /api/rentals should return 201 with the new reservation and remaining hold time")
    void givenFreeCar_whenReserve_thenReturn201WithReservation() throws Exception {
        when(rentalService.reserve(1L, PERIOD)).thenReturn(reservation());

        mockMvc.perform(post("/api/rentals").contentType(MediaType.APPLICATION_JSON).content(RESERVE_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.status").value("RESERVED"))
                .andExpect(jsonPath("$.car.licensePlate").value("SED-001"))
                .andExpect(jsonPath("$.endDateTime").value("2026-12-03T10:00:00"))
                .andExpect(jsonPath("$.days").value(2))
                .andExpect(jsonPath("$.reservedUntil").value("2026-11-30T12:07:00"))
                .andExpect(jsonPath("$.holdSecondsRemaining").value(420))
                .andExpect(jsonPath("$.customer").isEmpty());
    }

    @Test
    @DisplayName("POST /api/rentals should return 409 when the car is not available")
    void givenTakenCar_whenReserve_thenReturn409() throws Exception {
        when(rentalService.reserve(eq(1L), any())).thenThrow(new CarUnavailableException("Car SED-001 is not available"));

        mockMvc.perform(post("/api/rentals").contentType(MediaType.APPLICATION_JSON).content(RESERVE_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Car SED-001 is not available"));
    }

    @Test
    @DisplayName("POST /api/rentals/{id}/book should pass the customer's details and return the booking")
    void givenValidDetails_whenBook_thenReturn200WithBooking() throws Exception {
        // Arrange
        BookingDetails expected = new BookingDetails(TestData.CUSTOMER, PaymentType.MONOPOLY_MONEY,
                Set.of(ExtraFeature.CHRISTMAS_LIGHTS, ExtraFeature.WASH_AFTER_USE));
        Rental booked = reservation();
        booked.book(NOW, expected);
        when(rentalService.book(42L, expected)).thenReturn(booked);

        // Act & Assert
        mockMvc.perform(post("/api/rentals/42/book").contentType(MediaType.APPLICATION_JSON).content(BOOK_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BOOKED"))
                .andExpect(jsonPath("$.reservedUntil").isEmpty())
                .andExpect(jsonPath("$.holdSecondsRemaining").isEmpty())
                .andExpect(jsonPath("$.customer.name").value("Jane Doe"))
                .andExpect(jsonPath("$.customer.email").value("jane@example.com"))
                .andExpect(jsonPath("$.paymentType").value("MONOPOLY_MONEY"))
                .andExpect(jsonPath("$.extras[0]").value("WASH_AFTER_USE"))
                .andExpect(jsonPath("$.extras[1]").value("CHRISTMAS_LIGHTS"));
    }

    @Test
    @DisplayName("POST /api/rentals/{id}/book should return 400 with field messages for invalid details")
    void givenInvalidDetails_whenBook_thenReturn400() throws Exception {
        String invalid = """
                {"name": " ", "phone": "call me", "email": "not-an-email", "paymentType": null}
                """;

        mockMvc.perform(post("/api/rentals/42/book").contentType(MediaType.APPLICATION_JSON).content(invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(allOf(
                        containsString("email"),
                        containsString("name"),
                        containsString("paymentType"),
                        containsString("phone must be a valid phone number"))));

        verifyNoInteractions(rentalService);
    }

    @Test
    @DisplayName("POST /api/rentals/{id}/book should return 409 when the reservation has expired")
    void givenExpiredReservation_whenBook_thenReturn409() throws Exception {
        when(rentalService.book(eq(42L), any())).thenThrow(new ReservationExpiredException("Reservation 42 expired"));

        mockMvc.perform(post("/api/rentals/42/book").contentType(MediaType.APPLICATION_JSON).content(BOOK_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Reservation 42 expired"));
    }

    @Test
    @DisplayName("POST /api/rentals/{id}/cancel should return 200 with the cancelled rental")
    void givenBooking_whenCancel_thenReturn200WithCancelledRental() throws Exception {
        // Arrange
        Rental cancelled = reservation();
        cancelled.book(NOW, TestData.BOOKING);
        cancelled.cancel(NOW);
        when(rentalService.cancel(42L)).thenReturn(cancelled);

        // Act & Assert
        mockMvc.perform(post("/api/rentals/42/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.car.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.cancelledAt").value("2026-11-30T12:00:00"))
                .andExpect(jsonPath("$.cancellable").value(false))
                .andExpect(jsonPath("$.customer.name").value("Jane Doe"));
    }

    @Test
    @DisplayName("POST /api/rentals/{id}/cancel should return 409 when the rental cannot be cancelled")
    void givenStartedBooking_whenCancel_thenReturn409() throws Exception {
        when(rentalService.cancel(43L)).thenThrow(new InvalidRentalStateException("Booking 43 started"));

        mockMvc.perform(post("/api/rentals/43/cancel"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Booking 43 started"));
    }

    @Test
    @DisplayName("GET /api/rentals/{id} should report a booking before pick-up as cancellable")
    void givenBookingBeforePickUp_whenGet_thenCancellable() throws Exception {
        Rental booked = reservation();
        booked.book(NOW, TestData.BOOKING);
        when(rentalService.getRental(42L)).thenReturn(booked);

        mockMvc.perform(get("/api/rentals/42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancellable").value(true))
                .andExpect(jsonPath("$.cancelledAt").isEmpty());
    }

    @Test
    @DisplayName("GET /api/rentals should list active reservations and bookings in service order")
    void givenActiveRentals_whenList_thenReturn200WithRentals() throws Exception {
        Rental booked = reservation();
        booked.book(NOW, TestData.BOOKING);
        Rental reserved = Rental.reserve(car, new RentalPeriod(PERIOD.start().plusDays(5), 1), NOW);
        ReflectionTestUtils.setField(reserved, "id", 43L);
        when(rentalService.getActiveRentals()).thenReturn(List.of(booked, reserved));

        mockMvc.perform(get("/api/rentals"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(42))
                .andExpect(jsonPath("$[0].status").value("BOOKED"))
                .andExpect(jsonPath("$[1].id").value(43))
                .andExpect(jsonPath("$[1].status").value("RESERVED"))
                .andExpect(jsonPath("$[1].holdSecondsRemaining").value(600));
    }

    @Test
    @DisplayName("GET /api/rentals should return an empty list when nothing is reserved or booked")
    void givenNoRentals_whenList_thenReturnEmptyArray() throws Exception {
        when(rentalService.getActiveRentals()).thenReturn(List.of());

        mockMvc.perform(get("/api/rentals"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    @DisplayName("BookingRequest should trim the customer's details")
    void givenPaddedDetails_whenConverted_thenTrimmed() {
        var request = new BookingRequest(
                " Jane Doe ", " +48 123 456 789 ", " jane@example.com ", PaymentType.SMILES, null);

        BookingDetails details = request.toBookingDetails();

        assertThat(details.customer())
                .isEqualTo(new Customer("Jane Doe", "+48 123 456 789", "jane@example.com"));
        assertThat(details.extras()).isEmpty();
    }
}
