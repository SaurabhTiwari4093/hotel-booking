package com.hotelbooking.domain.cancellation;

import com.hotelbooking.domain.booking.Booking;
import com.hotelbooking.domain.common.Guard;
import com.hotelbooking.domain.common.Money;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Full refund when the guest cancels at least {@code fullRefundDaysBeforeCheckIn} days before check-in;
 * a partial refund of {@code lateRefundPercent} after that.
 */
public class FlexibleCancellationPolicy implements CancellationPolicy {

    private final int fullRefundDaysBeforeCheckIn;
    private final int lateRefundPercent;

    public FlexibleCancellationPolicy(int fullRefundDaysBeforeCheckIn, int lateRefundPercent) {
        Guard.require(fullRefundDaysBeforeCheckIn >= 0, "fullRefundDaysBeforeCheckIn must not be negative");
        Guard.require(lateRefundPercent >= 0 && lateRefundPercent <= 100, "lateRefundPercent must be between 0 and 100");
        this.fullRefundDaysBeforeCheckIn = fullRefundDaysBeforeCheckIn;
        this.lateRefundPercent = lateRefundPercent;
    }

    @Override
    public Money refundFor(Booking booking, LocalDate cancellationDate) {
        long daysBeforeCheckIn = ChronoUnit.DAYS.between(cancellationDate, booking.stay().checkIn());
        return daysBeforeCheckIn >= fullRefundDaysBeforeCheckIn
                ? booking.totalPrice()
                : booking.totalPrice().percent(lateRefundPercent);
    }
}
