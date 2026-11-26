package com.interviewapp.server.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;

/**
 * Time-related configuration.
 *
 * <p>Provides the {@link Clock} used by services (injectable, so tests can
 * fix the time) and enables scheduled jobs (expired-reservation cleanup).
 */
@Configuration
@EnableScheduling
public class TimeConfig {

    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}
