package com.hotelbooking.infrastructure.config;

import com.hotelbooking.domain.cancellation.CancellationPolicy;
import com.hotelbooking.domain.cancellation.FlexibleCancellationPolicy;
import com.hotelbooking.domain.cancellation.NonRefundableCancellationPolicy;
import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.pricing.PricingStrategy;
import com.hotelbooking.domain.pricing.StandardPricingStrategy;
import com.hotelbooking.domain.property.RoomType;
import com.hotelbooking.domain.property.RoomTypeId;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class BusinessPolicyConfigTest {

    private static final RoomType DELUXE = new RoomType(RoomTypeId.newId(), "Deluxe", 2, 5, Money.of(2000));
    private static final LocalDate A_SATURDAY = LocalDate.of(2027, 1, 9);

    private final ApplicationContextRunner contextRunner =
            new ApplicationContextRunner().withUserConfiguration(PolicyConfiguration.class);

    @Test
    void withoutSettingsPricingIsStandardAndCancellationIsFlexible() {
        contextRunner.run(context -> {
            assertThat(context.getBean(PricingStrategy.class)).isInstanceOf(StandardPricingStrategy.class);
            assertThat(context.getBean(CancellationPolicy.class)).isInstanceOf(FlexibleCancellationPolicy.class);
        });
    }

    @Test
    void weekendPricingUsesTheConfiguredSurcharge() {
        contextRunner
                .withPropertyValues("hotel-booking.pricing.strategy=weekend",
                        "hotel-booking.pricing.weekend-surcharge-percent=50")
                .run(context -> assertThat(context.getBean(PricingStrategy.class).nightlyRate(DELUXE, A_SATURDAY))
                        .isEqualTo(Money.of(3000)));
    }

    @Test
    void theCancellationPolicyCanBeSwitchedToNonRefundable() {
        contextRunner
                .withPropertyValues("hotel-booking.cancellation.policy=non-refundable")
                .run(context -> assertThat(context.getBean(CancellationPolicy.class))
                        .isInstanceOf(NonRefundableCancellationPolicy.class));
    }

    @Test
    void aMistypedPricingStrategyStopsStartup() {
        contextRunner
                .withPropertyValues("hotel-booking.pricing.strategy=wekend")
                .run(context -> assertThat(context).hasFailed());
    }

    @Configuration
    @EnableConfigurationProperties({PricingProperties.class, CancellationProperties.class})
    @Import(BusinessPolicyConfig.class)
    static class PolicyConfiguration {
    }
}
