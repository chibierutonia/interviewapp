package com.interviewapp.server.service;

import com.interviewapp.server.dao.CarRepository;
import com.interviewapp.server.dao.RentalRepository;
import com.interviewapp.server.TestData;
import com.interviewapp.server.model.Car;
import com.interviewapp.server.model.CarStatus;
import com.interviewapp.server.model.CarType;
import com.interviewapp.server.model.Rental;
import com.interviewapp.server.model.RentalPeriod;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Unit test for {@link CarService} (service layer).
 *
 * <p>Uses Mockito to mock the repositories and a fixed {@link Clock}.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("CarService – Service Layer Tests")
class CarServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 9, 0);

    @Mock
    private CarRepository carRepository;

    @Mock
    private RentalRepository rentalRepository;

    private CarService carService;

    @BeforeEach
    void setUp() {
        ZoneId zone = ZoneId.systemDefault();
        Clock clock = Clock.fixed(NOW.atZone(zone).toInstant(), zone);
        carService = new CarService(carRepository, rentalRepository, clock);
    }

    @Test
    @DisplayName("findAvailableCars() should query the requested period, type and current time")
    void givenPeriodAndType_whenFindAvailable_thenRepositoryQueriedWithPeriodBounds() {
        // Arrange
        RentalPeriod period = new RentalPeriod(NOW.plusDays(1), 2);
        Car van = new Car(CarType.VAN, "VAN-001");
        when(carRepository.findAvailable(CarType.VAN, period.start(), period.end(), NOW)).thenReturn(List.of(van));

        // Act
        List<Car> result = carService.findAvailableCars(period, CarType.VAN);

        // Assert
        assertThat(result).containsExactly(van);
    }

    @Test
    @DisplayName("getCurrentStatus() should report RESERVED/BOOKED for cars in an active rental, else AVAILABLE")
    void givenActiveRental_whenGetCurrentStatus_thenDerivedFromRental() {
        // Arrange
        Car car = new Car(CarType.SEDAN, "SED-001");
        ReflectionTestUtils.setField(car, "id", 1L);
        Rental rental = Rental.reserve(car, new RentalPeriod(NOW, 1), NOW);
        rental.book(NOW, TestData.BOOKING);
        when(rentalRepository.findActiveAt(NOW)).thenReturn(List.of(rental));

        // Act & Assert
        assertThat(carService.getCurrentStatus(1L)).isEqualTo(CarStatus.BOOKED);
        assertThat(carService.getCurrentStatus(2L)).isEqualTo(CarStatus.AVAILABLE);
    }
}
