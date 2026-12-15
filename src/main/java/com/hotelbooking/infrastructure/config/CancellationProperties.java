package com.hotelbooking.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param policy                      which cancellation policy decides refunds
 * @param fullRefundDaysBeforeCheckIn under {@code flexible}: cancelling at least this many days ahead refunds in full
 * @param lateRefundPercent           under {@code flexible}: the share refunded for a later cancellation
 */
@ConfigurationProperties("hotel-booking.cancellation")
public record CancellationProperties(@DefaultValue("flexible") Policy policy,
                                     @DefaultValue("2") int fullRefundDaysBeforeCheckIn,
                                     @DefaultValue("50") int lateRefundPercent) {

    public enum Policy { FLEXIBLE, NON_REFUNDABLE }
}
