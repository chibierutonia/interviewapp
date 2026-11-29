package com.interviewapp.server.endpoint;

import com.interviewapp.server.service.CarService;
import com.interviewapp.server.service.RentalService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Invalid input must produce a clear 4xx RFC 9457 problem response (never a 500),
 * whichever layer detects it: JSON parsing, parameter binding, bean validation or the domain model.
 */
@WebMvcTest({CarController.class, RentalController.class})
@Import(ApiErrorHandlingTest.ClockConfig.class)
@DisplayName("API error handling – Endpoint Layer Tests")
class ApiErrorHandlingTest {

    @TestConfiguration
    static class ClockConfig {
        @Bean
        Clock clock() {
            ZoneId zone = ZoneId.systemDefault();
            return Clock.fixed(LocalDateTime.of(2026, 11, 30, 12, 0).atZone(zone).toInstant(), zone);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RentalService rentalService;

    @MockitoBean
    private CarService carService;

    private String reserveBody(String start, String days) {
        return "{\"carId\": 1, \"startDateTime\": " + start + ", \"days\": " + days + "}";
    }

    private void assertReserveRejected(String body) throws Exception {
        mockMvc.perform(post("/api/rentals").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        verifyNoInteractions(rentalService);
    }

    @Test
    @DisplayName("POST /api/rentals should return a 400 problem for malformed JSON")
    void givenMalformedJson_whenReserve_thenProblem400() throws Exception {
        assertReserveRejected("{\"carId\": 1,");
    }

    @Test
    @DisplayName("POST /api/rentals should return a 400 problem for an unparseable date")
    void givenBadDate_whenReserve_thenProblem400() throws Exception {
        assertReserveRejected(reserveBody("\"tomorrow\"", "2"));
    }

    @Test
    @DisplayName("POST /api/rentals should return a 400 problem for a non-numeric duration")
    void givenNonNumericDays_whenReserve_thenProblem400() throws Exception {
        assertReserveRejected(reserveBody("\"2026-12-01T10:00\"", "\"two\""));
    }

    @Test
    @DisplayName("POST /api/rentals should return a 400 problem for missing fields and out-of-range durations")
    void givenMissingOrOutOfRangeFields_whenReserve_thenProblem400() throws Exception {
        assertReserveRejected("{}");
        assertReserveRejected(reserveBody("\"2026-12-01T10:00\"", "0"));
        assertReserveRejected(reserveBody("\"2026-12-01T10:00\"", "31"));
    }

    @Test
    @DisplayName("POST /api/rentals should return a 400 problem, not a 500, for a start so late the end date overflows")
    void givenStartAtMaxDate_whenReserve_thenProblem400() throws Exception {
        assertReserveRejected(reserveBody("\"+999999999-12-31T23:59:59\"", "1"));
    }

    @Test
    @DisplayName("GET /api/cars/available should return a 400 problem for missing, malformed or unknown parameters")
    void givenBadSearchParameters_whenSearch_thenProblem400() throws Exception {
        mockMvc.perform(get("/api/cars/available").param("days", "1"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        mockMvc.perform(get("/api/cars/available").param("startDateTime", "not-a-date").param("days", "1"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        mockMvc.perform(get("/api/cars/available").param("startDateTime", "2026-12-01T10:00").param("days", "x"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        mockMvc.perform(get("/api/cars/available")
                        .param("startDateTime", "2026-12-01T10:00").param("days", "1").param("type", "TRUCK"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        verifyNoInteractions(carService);
    }

    @Test
    @DisplayName("GET /api/cars/available should return a 400 problem for a start so late the end date overflows")
    void givenStartAtMaxDate_whenSearch_thenProblem400() throws Exception {
        mockMvc.perform(get("/api/cars/available")
                        .param("startDateTime", "+999999999-12-31T23:59:59").param("days", "1"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(carService);
    }
}
