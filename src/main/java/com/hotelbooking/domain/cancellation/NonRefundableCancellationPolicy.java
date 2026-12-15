package com.hotelbooking.domain.cancellation;

import com.hotelbooking.domain.booking.Booking;
import com.hotelbooking.domain.common.Money;

import java.time.LocalDate;

/** The guest may still cancel, which frees the room for others, but nothing is refunded. */
public class NonRefundableCancellationPolicy implements CancellationPolicy {

    @Override
    public Money refundFor(Booking booking, LocalDate cancellationDate) {
        return Money.ZERO;
    }
}
