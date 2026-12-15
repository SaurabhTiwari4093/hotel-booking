package com.hotelbooking.domain.pricing;

import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.property.RoomType;

import java.time.LocalDate;

/** Every night costs the room type's base rate. */
public class StandardPricingStrategy implements PricingStrategy {

    @Override
    public Money nightlyRate(RoomType roomType, LocalDate night) {
        return roomType.nightlyRate();
    }
}
