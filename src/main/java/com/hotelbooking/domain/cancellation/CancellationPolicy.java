package com.hotelbooking.domain.cancellation;

import com.hotelbooking.domain.booking.Booking;
import com.hotelbooking.domain.common.Money;

import java.time.LocalDate;

/** Decides how much of a paid booking is refunded when the guest cancels. */
public interface CancellationPolicy {

    Money refundFor(Booking booking, LocalDate cancellationDate);
}
