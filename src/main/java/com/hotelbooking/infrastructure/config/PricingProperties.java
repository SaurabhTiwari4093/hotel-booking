package com.hotelbooking.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param strategy                which pricing strategy prices every stay
 * @param weekendSurchargePercent the extra charged for Friday and Saturday nights under {@code weekend}
 */
@ConfigurationProperties("hotel-booking.pricing")
public record PricingProperties(@DefaultValue("standard") Strategy strategy,
                                @DefaultValue("20") int weekendSurchargePercent) {

    public enum Strategy { STANDARD, WEEKEND }
}
