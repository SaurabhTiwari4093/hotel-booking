package com.hotelbooking.domain.pricing;

import com.hotelbooking.domain.common.Guard;
import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.property.RoomType;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;

/** Friday and Saturday nights cost the base rate plus a surcharge; other nights cost the base rate. */
public class WeekendPricingStrategy implements PricingStrategy {

    private static final Set<DayOfWeek> WEEKEND_NIGHTS = EnumSet.of(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY);

    private final int surchargePercent;

    public WeekendPricingStrategy(int surchargePercent) {
        Guard.require(surchargePercent >= 0, "surchargePercent must not be negative");
        this.surchargePercent = surchargePercent;
    }

    @Override
    public Money nightlyRate(RoomType roomType, LocalDate night) {
        Money baseRate = roomType.nightlyRate();
        return WEEKEND_NIGHTS.contains(night.getDayOfWeek())
                ? baseRate.plus(baseRate.percent(surchargePercent))
                : baseRate;
    }
}
