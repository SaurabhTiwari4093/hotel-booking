package com.hotelbooking.domain.pricing;

import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.common.StayDates;
import com.hotelbooking.domain.common.ValidationException;
import com.hotelbooking.domain.property.RoomType;
import com.hotelbooking.domain.property.RoomTypeId;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PricingStrategyTest {

    private static final RoomType DELUXE = new RoomType(RoomTypeId.newId(), "Deluxe", 2, 5, Money.of(2000));
    /** Thursday, Friday and Saturday nights. */
    private static final StayDates THURSDAY_TO_SUNDAY = new StayDates(LocalDate.of(2027, 1, 7), LocalDate.of(2027, 1, 10));

    @Test
    void standardPricingChargesTheBaseRateEveryNight() {
        assertThat(new StandardPricingStrategy().priceFor(DELUXE, THURSDAY_TO_SUNDAY)).isEqualTo(Money.of(6000));
    }

    @Test
    void weekendPricingAddsTheSurchargeOnFridayAndSaturdayNights() {
        Money price = new WeekendPricingStrategy(20).priceFor(DELUXE, THURSDAY_TO_SUNDAY);

        assertThat(price).isEqualTo(Money.of(2000 + 2400 + 2400));
    }

    @Test
    void aWeekendSurchargeCanBeZeroButNotNegative() {
        assertThat(new WeekendPricingStrategy(0).priceFor(DELUXE, THURSDAY_TO_SUNDAY)).isEqualTo(Money.of(6000));
        assertThatThrownBy(() -> new WeekendPricingStrategy(-1))
                .isInstanceOf(ValidationException.class)
                .hasMessage("surchargePercent must not be negative");
    }
}
