package com.hotelbooking.api.payment;

import com.hotelbooking.application.payment.PaymentResult;
import com.hotelbooking.domain.booking.BookingStatus;
import com.hotelbooking.domain.payment.Payment;
import com.hotelbooking.domain.payment.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * The payment attempt plus the booking's current status, so clients need no second call. A repeated
 * Idempotency-Key returns the payment as it is now, for example REFUNDED after a cancellation.
 */
public record PaymentResponse(
        String paymentId,
        String bookingId,
        PaymentStatus status,
        BigDecimal amount,
        String methodType,
        String methodReference,
        String gatewayReference,
        String declineReason,
        BigDecimal refundedAmount,
        Instant createdAt,
        BookingStatus bookingStatus) {

    static PaymentResponse from(PaymentResult result) {
        Payment payment = result.payment();
        return new PaymentResponse(
                payment.id().value(),
                payment.bookingId().value(),
                payment.status(),
                payment.amount().amount(),
                payment.method().type(),
                payment.method().reference(),
                payment.gatewayReference().orElse(null),
                payment.declineReason().orElse(null),
                payment.refundedAmount().amount(),
                payment.createdAt(),
                result.booking().status());
    }
}
