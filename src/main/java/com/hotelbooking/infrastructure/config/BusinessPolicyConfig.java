package com.hotelbooking.infrastructure.config;

import com.hotelbooking.domain.cancellation.CancellationPolicy;
import com.hotelbooking.domain.cancellation.FlexibleCancellationPolicy;
import com.hotelbooking.domain.cancellation.NonRefundableCancellationPolicy;
import com.hotelbooking.domain.pricing.PricingStrategy;
import com.hotelbooking.domain.pricing.StandardPricingStrategy;
import com.hotelbooking.domain.pricing.WeekendPricingStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Chooses the pricing strategy and cancellation policy from configuration; the domain classes stay free of
 * Spring. Adding a strategy or policy means one new class, one enum constant and one switch case here. The
 * compiler flags a missing case, and an unknown value in application.yml stops startup with the valid values.
 */
@Configuration
public class BusinessPolicyConfig {

    @Bean
    public PricingStrategy pricingStrategy(PricingProperties pricing) {
        return switch (pricing.strategy()) {
            case STANDARD -> new StandardPricingStrategy();
            case WEEKEND -> new WeekendPricingStrategy(pricing.weekendSurchargePercent());
        };
    }

    @Bean
    public CancellationPolicy cancellationPolicy(CancellationProperties cancellation) {
        return switch (cancellation.policy()) {
            case FLEXIBLE -> new FlexibleCancellationPolicy(
                    cancellation.fullRefundDaysBeforeCheckIn(), cancellation.lateRefundPercent());
            case NON_REFUNDABLE -> new NonRefundableCancellationPolicy();
        };
    }
}
