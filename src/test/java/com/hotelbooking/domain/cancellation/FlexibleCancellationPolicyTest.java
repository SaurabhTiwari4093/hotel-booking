package com.hotelbooking.domain.cancellation;

import com.hotelbooking.domain.booking.Booking;
import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.common.StayDates;
import com.hotelbooking.domain.common.ValidationException;
import com.hotelbooking.domain.property.PropertyId;
import com.hotelbooking.domain.property.RoomTypeId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FlexibleCancellationPolicyTest {

    private static final LocalDate CHECK_IN = LocalDate.of(2027, 1, 10);

    private final CancellationPolicy policy = new FlexibleCancellationPolicy(2, 50);

    @ParameterizedTest(name = "{0} days before check-in refunds {1}")
    @CsvSource({
            "9, 1000.00",
            "2, 1000.00",
            "1,  500.00",
    })
    void refundsInFullUntilTwoDaysBeforeCheckInAndHalfAfterThat(int daysBeforeCheckIn, String expectedRefund) {
        Booking booking = Booking.hold(PropertyId.newId(), RoomTypeId.newId(), "Asha", 2,
                new StayDates(CHECK_IN, CHECK_IN.plusDays(1)), Money.of(1000), Instant.EPOCH, Duration.ofMinutes(15));

        Money refund = policy.refundFor(booking, CHECK_IN.minusDays(daysBeforeCheckIn));

        assertThat(refund).isEqualTo(Money.of(expectedRefund));
    }

    @ParameterizedTest(name = "full refund {0} days before, late refund {1}%")
    @CsvSource({
            "-1,  50",
            " 2,  -1",
            " 2, 101",
    })
    void rejectsAPolicyOutsideTheAllowedRange(int fullRefundDaysBeforeCheckIn, int lateRefundPercent) {
        assertThatThrownBy(() -> new FlexibleCancellationPolicy(fullRefundDaysBeforeCheckIn, lateRefundPercent))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void acceptsTheEdgesOfTheAllowedRange() {
        assertThatCode(() -> new FlexibleCancellationPolicy(0, 0)).doesNotThrowAnyException();
        assertThatCode(() -> new FlexibleCancellationPolicy(0, 100)).doesNotThrowAnyException();
    }
}
