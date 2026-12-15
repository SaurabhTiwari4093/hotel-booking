package com.hotelbooking.domain.booking;

import com.hotelbooking.domain.common.BusinessRuleViolationException;
import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.common.StayDates;
import com.hotelbooking.domain.common.ValidationException;
import com.hotelbooking.domain.payment.PaymentId;
import com.hotelbooking.domain.property.PropertyId;
import com.hotelbooking.domain.property.RoomTypeId;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BookingTest {

    private static final Instant NOW = Instant.parse("2027-01-04T04:30:00Z");
    private static final Duration HOLD = Duration.ofMinutes(15);
    private static final LocalDate CHECK_IN = LocalDate.of(2027, 1, 10);

    private final Booking booking = Booking.hold(PropertyId.newId(), RoomTypeId.newId(), "Asha", 2,
            new StayDates(CHECK_IN, CHECK_IN.plusDays(2)), Money.of(4000), NOW, HOLD);

    @Test
    void aNewBookingWaitsForPaymentUntilItsHoldEnds() {
        assertThat(booking.status()).isEqualTo(BookingStatus.PENDING_PAYMENT);
        assertThat(booking.holdExpiresAt()).isEqualTo(NOW.plus(HOLD));
    }

    @Test
    void paymentConfirmsTheBooking() {
        PaymentId paymentId = PaymentId.newId();

        booking.confirm(paymentId, NOW);

        assertThat(booking.status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(booking.paymentId()).contains(paymentId);
    }

    @Test
    void cannotBeConfirmedTwice() {
        booking.confirm(PaymentId.newId(), NOW);

        assertThatThrownBy(() -> booking.confirm(PaymentId.newId(), NOW))
                .isInstanceOf(InvalidBookingStateException.class);
    }

    @Test
    void cannotBePaidOnceTheHoldHasEnded() {
        assertThatThrownBy(() -> booking.confirm(PaymentId.newId(), NOW.plus(HOLD)))
                .isInstanceOf(BookingHoldExpiredException.class);
        assertThat(booking.status()).isEqualTo(BookingStatus.PENDING_PAYMENT);
    }

    @Test
    void anExpiredBookingGivesTheSameAnswerWhenPaidAsOneTheSweepHasNotReachedYet() {
        Instant afterHold = NOW.plus(HOLD);
        assertThatThrownBy(() -> booking.ensurePayable(afterHold)).isInstanceOf(BookingHoldExpiredException.class);

        booking.expire(afterHold);

        assertThatThrownBy(() -> booking.ensurePayable(afterHold)).isInstanceOf(BookingHoldExpiredException.class);
    }

    @Test
    void expiresOnlyAfterTheHoldHasEnded() {
        assertThatThrownBy(() -> booking.expire(NOW.plus(HOLD).minusSeconds(1)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("is held for payment until");

        booking.expire(NOW.plus(HOLD));

        assertThat(booking.status()).isEqualTo(BookingStatus.EXPIRED);
    }

    @Test
    void cancellingRecordsTheRefund() {
        booking.confirm(PaymentId.newId(), NOW);

        LocalDate cancellationDate = booking.startCancellation(CHECK_IN.minusDays(1), NOW);
        booking.cancel(Money.of(2000));

        assertThat(cancellationDate).isEqualTo(CHECK_IN.minusDays(1));
        assertThat(booking.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(booking.refundAmount()).contains(Money.of(2000));
    }

    @Test
    void aPaidBookingCannotBeCancelledOnOrAfterTheCheckInDate() {
        booking.confirm(PaymentId.newId(), NOW);

        assertThatThrownBy(() -> booking.startCancellation(CHECK_IN, NOW))
                .isInstanceOf(BusinessRuleViolationException.class)
                .extracting("errorCode").isEqualTo("CANCELLATION_WINDOW_CLOSED");
    }

    @Test
    void aRetriedCancellationIsJudgedOnTheFirstAttemptsDate() {
        booking.confirm(PaymentId.newId(), NOW);
        booking.startCancellation(CHECK_IN.minusDays(3), NOW);

        // The first attempt's refund timed out; the guest retries on check-in day, when the window is closed.
        assertThat(booking.startCancellation(CHECK_IN, NOW)).isEqualTo(CHECK_IN.minusDays(3));
    }

    @Test
    void anUnpaidBookingWhoseHoldEndedCountsAsExpiredWhetherOrNotTheSweepRan() {
        Instant afterHold = NOW.plus(HOLD);
        assertThatThrownBy(() -> booking.startCancellation(CHECK_IN.minusDays(5), afterHold))
                .isInstanceOf(BookingHoldExpiredException.class);

        booking.expire(afterHold);

        assertThatThrownBy(() -> booking.startCancellation(CHECK_IN.minusDays(5), afterHold))
                .isInstanceOf(BookingHoldExpiredException.class);
    }

    @Test
    void aCancelledBookingCannotBeCancelledAgain() {
        booking.startCancellation(CHECK_IN.minusDays(5), NOW);
        booking.cancel(Money.ZERO);

        assertThatThrownBy(() -> booking.startCancellation(CHECK_IN.minusDays(5), NOW))
                .isInstanceOf(InvalidBookingStateException.class);
    }

    @Test
    void aRefundCannotExceedTheBookingPrice() {
        booking.confirm(PaymentId.newId(), NOW);

        booking.startCancellation(CHECK_IN.minusDays(5), NOW);

        assertThatThrownBy(() -> booking.cancel(Money.of("4000.01")))
                .isInstanceOf(ValidationException.class)
                .hasMessage("refund cannot exceed the booking price");
        assertThat(booking.status()).isEqualTo(BookingStatus.CANCELLING);
    }

    @Test
    void aPaidBookingIsCancellingUntilItsRefundIsRecorded() {
        booking.confirm(PaymentId.newId(), NOW);

        booking.startCancellation(CHECK_IN.minusDays(5), NOW);

        assertThat(booking.status()).isEqualTo(BookingStatus.CANCELLING);
        assertThatThrownBy(() -> booking.confirm(PaymentId.newId(), NOW))
                .isInstanceOf(InvalidBookingStateException.class);
    }

    @Test
    void anUnpaidHoldCanBeLetGoOnItsCheckInDay() {
        assertThat(booking.startCancellation(CHECK_IN, NOW)).isEqualTo(CHECK_IN);
        booking.cancel(Money.ZERO);

        assertThat(booking.status()).isEqualTo(BookingStatus.CANCELLED);
    }

    @Test
    void cancelMustFollowStartCancellation() {
        assertThatThrownBy(() -> booking.cancel(Money.ZERO)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aCancellationCompletesOnlyOnce() {
        booking.startCancellation(CHECK_IN.minusDays(5), NOW);
        booking.cancel(Money.ZERO);

        assertThatThrownBy(() -> booking.cancel(Money.ZERO)).isInstanceOf(InvalidBookingStateException.class);
    }
}
