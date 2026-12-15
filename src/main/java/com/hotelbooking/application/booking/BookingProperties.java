package com.hotelbooking.application.booking;

import com.hotelbooking.domain.common.Guard;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * @param holdDuration  how long a new booking keeps its room while the guest pays
 * @param maxStayNights the longest stay that can be searched for or booked
 * @param maxDaysAhead  how far ahead a stay can start, so no one can hold rooms years in advance
 */
@ConfigurationProperties("hotel-booking.booking")
public record BookingProperties(@DefaultValue("PT15M") Duration holdDuration,
                                @DefaultValue("30") int maxStayNights,
                                @DefaultValue("365") int maxDaysAhead) {

    public BookingProperties {
        Guard.require(holdDuration.isPositive(), "hold duration must be positive");
        Guard.positive(maxStayNights, "maxStayNights");
        Guard.positive(maxDaysAhead, "maxDaysAhead");
    }
}
