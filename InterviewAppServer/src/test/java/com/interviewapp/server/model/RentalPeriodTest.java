package com.interviewapp.server.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit test for {@link RentalPeriod}: interval arithmetic and boundaries.
 *
 * <p>A day is a calendar day on the local wall clock (same time of day, N days later);
 * the period is the half-open interval [start, end).
 */
@DisplayName("RentalPeriod – Model Tests")
class RentalPeriodTest {

    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 1, 10, 0);
    private static final RentalPeriod THREE_DAYS = new RentalPeriod(START, 3);   // [Dec 1 10:00, Dec 4 10:00)

    @Test
    @DisplayName("end() should be the same time of day after the given number of days, also across month and year ends")
    void givenPeriod_whenEnd_thenSameTimeOfDay() {
        assertThat(THREE_DAYS.end()).isEqualTo(LocalDateTime.of(2026, 12, 4, 10, 0));
        assertThat(new RentalPeriod(LocalDateTime.of(2026, 12, 31, 23, 30), 1).end())
                .isEqualTo(LocalDateTime.of(2027, 1, 1, 23, 30));
        assertThat(new RentalPeriod(LocalDateTime.of(2028, 2, 28, 8, 0), 2).end())   // leap year
                .isEqualTo(LocalDateTime.of(2028, 3, 1, 8, 0));
    }

    @Test
    @DisplayName("overlaps() should treat back-to-back periods as free, in both directions")
    void givenAdjacentPeriods_whenOverlaps_thenFalse() {
        LocalDateTime end = THREE_DAYS.end();

        assertThat(THREE_DAYS.overlaps(end, end.plusDays(2))).isFalse();          // next rental starts at our end
        assertThat(THREE_DAYS.overlaps(START.minusDays(2), START)).isFalse();     // previous rental ends at our start
    }

    @Test
    @DisplayName("overlaps() should detect any shared moment: a minute at either edge, containment, identity")
    void givenSharedMoment_whenOverlaps_thenTrue() {
        LocalDateTime end = THREE_DAYS.end();

        assertThat(THREE_DAYS.overlaps(end.minusMinutes(1), end.plusDays(1))).isTrue();
        assertThat(THREE_DAYS.overlaps(START.minusDays(1), START.plusMinutes(1))).isTrue();
        assertThat(THREE_DAYS.overlaps(START.plusDays(1), START.plusDays(2))).isTrue();     // contained
        assertThat(THREE_DAYS.overlaps(START.minusDays(5), end.plusDays(5))).isTrue();      // contains us
        assertThat(THREE_DAYS.overlaps(START, end)).isTrue();                               // identical
    }

    @Test
    @DisplayName("a period should accept the 1-day and 30-day limits and reject anything outside")
    void givenDurationBoundaries_whenCreated_thenLimitsEnforced() {
        assertThat(new RentalPeriod(START, RentalPeriod.MIN_DAYS).days()).isEqualTo(1);
        assertThat(new RentalPeriod(START, RentalPeriod.MAX_DAYS).days()).isEqualTo(30);

        assertThatThrownBy(() -> new RentalPeriod(START, RentalPeriod.MIN_DAYS - 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RentalPeriod(START, RentalPeriod.MAX_DAYS + 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RentalPeriod(START, Integer.MIN_VALUE))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("a period should reject a missing start")
    void givenNullStart_whenCreated_thenRejected() {
        assertThatThrownBy(() -> new RentalPeriod(null, 1)).isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("a period whose end cannot be represented should be rejected as invalid input, not blow up later")
    void givenStartTooCloseToMaxDate_whenCreated_thenIllegalArgument() {
        assertThatThrownBy(() -> new RentalPeriod(LocalDateTime.MAX, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("out of range");
    }
}
