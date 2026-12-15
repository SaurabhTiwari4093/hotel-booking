package com.hotelbooking.domain.common;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StayDatesTest {

    private static final LocalDate JAN_10 = LocalDate.of(2027, 1, 10);

    @Test
    void coversEachNightFromCheckInUpToButNotIncludingCheckOut() {
        StayDates stay = new StayDates(JAN_10, JAN_10.plusDays(2));

        assertThat(stay.numberOfNights()).isEqualTo(2);
        assertThat(stay.nights()).containsExactly(JAN_10, JAN_10.plusDays(1));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void rejectsCheckOutOnOrBeforeCheckIn(int checkOutOffsetDays) {
        assertThatThrownBy(() -> new StayDates(JAN_10, JAN_10.plusDays(checkOutOffsetDays)))
                .isInstanceOf(ValidationException.class)
                .hasMessage("checkOut must be after checkIn");
    }

    @Test
    void canBeBookedFromTodayOnwards() {
        new StayDates(JAN_10, JAN_10.plusDays(1)).ensureBookableOn(JAN_10, 30, 365);

        assertThatThrownBy(() -> new StayDates(JAN_10, JAN_10.plusDays(1)).ensureBookableOn(JAN_10.plusDays(1), 30, 365))
                .isInstanceOf(ValidationException.class)
                .hasMessage("checkIn must not be in the past");
    }

    @Test
    void cannotBeLongerThanTheMaximumStay() {
        StayDates elevenNights = new StayDates(JAN_10, JAN_10.plusDays(11));

        assertThatThrownBy(() -> elevenNights.ensureBookableOn(JAN_10, 10, 365))
                .isInstanceOf(ValidationException.class)
                .hasMessage("a stay cannot be longer than 10 nights");
    }

    @Test
    void aStayLongEnoughToOverflowAnIntIsStillTooLong() {
        // 2^32 + 1 nights does not fit in an int; it must still be rejected as too long, not overflow.
        StayDates millionsOfYears = new StayDates(JAN_10, JAN_10.plusDays((1L << 32) + 1));

        assertThatThrownBy(() -> millionsOfYears.ensureBookableOn(JAN_10, 30, 365))
                .isInstanceOf(ValidationException.class)
                .hasMessage("a stay cannot be longer than 30 nights");
    }

    @Test
    void aStayOfExactlyTheMaximumLengthIsAllowed() {
        StayDates tenNights = new StayDates(JAN_10, JAN_10.plusDays(10));

        assertThatCode(() -> tenNights.ensureBookableOn(JAN_10, 10, 365)).doesNotThrowAnyException();
    }

    @Test
    void cannotStartMoreThanTheBookingHorizonAhead() {
        new StayDates(JAN_10.plusDays(365), JAN_10.plusDays(366)).ensureBookableOn(JAN_10, 30, 365);

        assertThatThrownBy(() -> new StayDates(JAN_10.plusDays(366), JAN_10.plusDays(367)).ensureBookableOn(JAN_10, 30, 365))
                .isInstanceOf(ValidationException.class)
                .hasMessage("checkIn can be at most 365 days ahead");
    }
}
