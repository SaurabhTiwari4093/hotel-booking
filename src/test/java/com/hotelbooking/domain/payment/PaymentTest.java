package com.hotelbooking.domain.payment;

import com.hotelbooking.domain.booking.BookingId;
import com.hotelbooking.domain.common.BusinessRuleViolationException;
import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.common.ValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentTest {

    private static final BookingId BOOKING_ID = BookingId.newId();
    private static final PaymentMethod UPI = new UpiPayment("asha@okbank");
    private static final Instant NOW = Instant.parse("2027-01-04T04:30:00Z");

    private final Payment payment = Payment.succeeded(BOOKING_ID, "key-1", Money.of(4000), UPI, "charge-1", NOW);

    @Test
    void aRefundCannotExceedTheAmountPaid() {
        assertThatThrownBy(() -> payment.ensureRefundable(Money.of("4000.01")))
                .isInstanceOf(ValidationException.class)
                .hasMessage("refund cannot exceed the amount paid");
    }

    @Test
    void onlyASuccessfulPaymentCanBeRefunded() {
        Payment declined = Payment.declined(BOOKING_ID, "key-2", Money.of(4000), UPI, "Insufficient funds", NOW);

        assertThatThrownBy(() -> declined.ensureRefundable(Money.of(1000)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .extracting("errorCode").isEqualTo("REFUND_NOT_ALLOWED");
    }

    @Test
    void aPaymentIsRefundedAtMostOnce() {
        payment.recordRefund(Money.of(2000), "refund-1");

        assertThatThrownBy(() -> payment.recordRefund(Money.of(2000), "refund-2"))
                .isInstanceOf(BusinessRuleViolationException.class)
                .extracting("errorCode").isEqualTo("REFUND_NOT_ALLOWED");
        assertThat(payment.refundedAmount()).isEqualTo(Money.of(2000));
        assertThat(payment.refundReference()).contains("refund-1");
    }

    @Test
    void aUpiAddressMustLookLikeNameAtBank() {
        assertThatThrownBy(() -> new UpiPayment("asha"))
                .isInstanceOf(ValidationException.class)
                .hasMessage("vpa must look like name@bank");
    }

    @ParameterizedTest
    @ValueSource(strings = {"4111111111111111", "4111 1111 1111 1111", "4111-1111-1111-1111", "4111.1111.1111.1111"})
    void aCardNumberIsNotAcceptedAsACardToken(String cardNumber) {
        assertThatThrownBy(() -> new CardPayment(cardNumber))
                .isInstanceOf(ValidationException.class)
                .hasMessage("cardToken must be a token from the payment gateway, not a card number");
    }
}
