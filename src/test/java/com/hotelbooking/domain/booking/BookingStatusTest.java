package com.hotelbooking.domain.booking;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/** The whole state machine as a table: every pair of statuses and whether the move is allowed. */
class BookingStatusTest {

    @ParameterizedTest(name = "{0} -> {1}: {2}")
    @CsvSource({
            "PENDING_PAYMENT, PENDING_PAYMENT, false",
            "PENDING_PAYMENT, CONFIRMED,       true",
            "PENDING_PAYMENT, CANCELLING,      false",
            "PENDING_PAYMENT, CANCELLED,       true",
            "PENDING_PAYMENT, EXPIRED,         true",
            "CONFIRMED,       PENDING_PAYMENT, false",
            "CONFIRMED,       CONFIRMED,       false",
            "CONFIRMED,       CANCELLING,      true",
            "CONFIRMED,       CANCELLED,       false",
            "CONFIRMED,       EXPIRED,         false",
            "CANCELLING,      PENDING_PAYMENT, false",
            "CANCELLING,      CONFIRMED,       false",
            "CANCELLING,      CANCELLING,      false",
            "CANCELLING,      CANCELLED,       true",
            "CANCELLING,      EXPIRED,         false",
            "CANCELLED,       PENDING_PAYMENT, false",
            "CANCELLED,       CONFIRMED,       false",
            "CANCELLED,       CANCELLING,      false",
            "CANCELLED,       CANCELLED,       false",
            "CANCELLED,       EXPIRED,         false",
            "EXPIRED,         PENDING_PAYMENT, false",
            "EXPIRED,         CONFIRMED,       false",
            "EXPIRED,         CANCELLING,      false",
            "EXPIRED,         CANCELLED,       false",
            "EXPIRED,         EXPIRED,         false",
    })
    void allowsOnlyTheDocumentedTransitions(BookingStatus from, BookingStatus to, boolean allowed) {
        assertThat(from.canMoveTo(to)).isEqualTo(allowed);
    }
}
