package com.interviewapp.server.config;

import com.interviewapp.server.dao.CarRepository;
import com.interviewapp.server.model.Car;
import com.interviewapp.server.model.CarType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Data seeder configuration.
 *
 * <p>Inserts the rental fleet into the H2 database on startup:
 * 3 sedans, 4 SUVs and 5 vans (see {@link CarType#getFleetSize()}),
 * with licence plates like {@code SED-001}, {@code SUV-002}, {@code VAN-005}.
 */
@Configuration
public class DataSeederConfig {

    private static final Logger log = LoggerFactory.getLogger(DataSeederConfig.class);

    @Bean
    CommandLineRunner seedDatabase(CarRepository carRepository) {
        return args -> {
            if (carRepository.count() > 0) {
                return;
            }
            for (CarType type : CarType.values()) {
                for (int n = 1; n <= type.getFleetSize(); n++) {
                    carRepository.save(new Car(type, licensePlate(type, n)));
                }
            }
            log.info("Seeded {} cars into the database.", carRepository.count());
        };
    }

    private static String licensePlate(CarType type, int number) {
        return "%s-%03d".formatted(type.name().substring(0, 3), number);
    }
}
