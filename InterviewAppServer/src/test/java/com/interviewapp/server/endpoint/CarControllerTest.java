package com.interviewapp.server.endpoint;

import com.interviewapp.server.model.Car;
import com.interviewapp.server.model.CarType;
import com.interviewapp.server.model.RentalPeriod;
import com.interviewapp.server.service.CarService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Unit test for {@link CarController} (endpoint layer).
 *
 * <p>Uses {@code @WebMvcTest} to load only the web layer and
 * {@code @MockitoBean} to provide a stubbed {@link CarService}.
 */
@WebMvcTest(CarController.class)
@DisplayName("CarController – Endpoint Layer Tests")
class CarControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CarService carService;

    @Test
    @DisplayName("GET /api/cars/available should return 200 with the available cars for the period and type")
    void givenValidSearch_whenSearchAvailable_thenReturn200WithCars() throws Exception {
        // Arrange
        Car suv = new Car(CarType.SUV, "SUV-002");
        ReflectionTestUtils.setField(suv, "id", 5L);
        RentalPeriod period = new RentalPeriod(LocalDateTime.of(2026, 12, 1, 10, 0), 3);
        when(carService.findAvailableCars(period, CarType.SUV)).thenReturn(List.of(suv));

        // Act & Assert
        mockMvc.perform(get("/api/cars/available")
                        .param("startDateTime", "2026-12-01T10:00")
                        .param("days", "3")
                        .param("type", "SUV"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(5))
                .andExpect(jsonPath("$[0].type").value("SUV"))
                .andExpect(jsonPath("$[0].licensePlate").value("SUV-002"))
                .andExpect(jsonPath("$[0].status").value("AVAILABLE"));
    }

    @Test
    @DisplayName("GET /api/cars/available without a type should search all types")
    void givenNoType_whenSearchAvailable_thenSearchesAnyType() throws Exception {
        when(carService.findAvailableCars(any(), isNull())).thenReturn(List.of());

        mockMvc.perform(get("/api/cars/available")
                        .param("startDateTime", "2026-12-01T10:00")
                        .param("days", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        verify(carService).findAvailableCars(new RentalPeriod(LocalDateTime.of(2026, 12, 1, 10, 0), 1), null);
    }

    @Test
    @DisplayName("GET /api/cars/available should return 400 for a duration outside 1–30 days")
    void givenInvalidDuration_whenSearchAvailable_thenReturn400() throws Exception {
        mockMvc.perform(get("/api/cars/available")
                        .param("startDateTime", "2026-12-01T10:00")
                        .param("days", "0"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(carService);
    }
}
