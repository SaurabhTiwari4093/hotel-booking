package com.hotelbooking.domain.pricing;

import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.common.StayDates;
import com.hotelbooking.domain.property.RoomType;

import java.time.LocalDate;

/**
 * Decides what a room costs. Hotels price per night, so a strategy only has to answer for one night;
 * the price of a stay is the sum of its nights. A strategy that prices the stay as a whole (a
 * length-of-stay discount, say) can override {@link #priceFor}.
 */
public interface PricingStrategy {

    Money nightlyRate(RoomType roomType, LocalDate night);

    default Money priceFor(RoomType roomType, StayDates stay) {
        return stay.nights()
                .map(night -> nightlyRate(roomType, night))
                .reduce(Money.ZERO, Money::plus);
    }
}
