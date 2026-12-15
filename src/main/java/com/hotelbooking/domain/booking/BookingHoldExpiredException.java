package com.hotelbooking.domain.booking;

import com.hotelbooking.domain.common.BusinessRuleViolationException;

import java.time.Instant;

public class BookingHoldExpiredException extends BusinessRuleViolationException {

    public BookingHoldExpiredException(BookingId bookingId, Instant holdExpiresAt) {
        super("BOOKING_HOLD_EXPIRED", "Booking " + bookingId + " was held for payment until " + holdExpiresAt
                + "; please book again");
    }
}
