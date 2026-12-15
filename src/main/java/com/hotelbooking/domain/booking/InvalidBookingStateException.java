package com.hotelbooking.domain.booking;

import com.hotelbooking.domain.common.BusinessRuleViolationException;

public class InvalidBookingStateException extends BusinessRuleViolationException {

    public InvalidBookingStateException(BookingId bookingId, BookingStatus current, BookingStatus requested) {
        super("INVALID_BOOKING_STATE", "Booking " + bookingId + " is " + current + " and cannot become " + requested);
    }
}
