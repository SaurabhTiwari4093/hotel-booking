package com.hotelbooking.domain.payment;

import com.hotelbooking.domain.booking.BookingId;
import com.hotelbooking.domain.common.BusinessRuleViolationException;
import com.hotelbooking.domain.common.Guard;
import com.hotelbooking.domain.common.Money;

import java.time.Instant;
import java.util.Optional;

/**
 * One attempt to charge a booking. A declined attempt is kept too, so that a retried request with the
 * same idempotency key gets the same answer instead of a second charge.
 */
public final class Payment {

    private final PaymentId id;
    private final BookingId bookingId;
    private final String idempotencyKey;
    private final Money amount;
    private final PaymentMethod method;
    private final Instant createdAt;
    private final String gatewayReference;
    private final String declineReason;
    private PaymentStatus status;
    private Money refundedAmount = Money.ZERO;
    private String refundReference;

    private Payment(BookingId bookingId, String idempotencyKey, Money amount, PaymentMethod method, Instant createdAt,
                    PaymentStatus status, String gatewayReference, String declineReason) {
        this.id = PaymentId.newId();
        this.bookingId = Guard.notNull(bookingId, "booking id");
        this.idempotencyKey = Guard.notBlank(idempotencyKey, "idempotencyKey");
        this.amount = Guard.notNull(amount, "amount");
        this.method = Guard.notNull(method, "payment method");
        this.createdAt = createdAt;
        this.status = status;
        this.gatewayReference = gatewayReference;
        this.declineReason = declineReason;
    }

    public static Payment succeeded(BookingId bookingId, String idempotencyKey, Money amount, PaymentMethod method,
                                    String gatewayReference, Instant now) {
        return new Payment(bookingId, idempotencyKey, amount, method, now, PaymentStatus.SUCCEEDED,
                Guard.notBlank(gatewayReference, "gatewayReference"), null);
    }

    public static Payment declined(BookingId bookingId, String idempotencyKey, Money amount, PaymentMethod method,
                                   String declineReason, Instant now) {
        return new Payment(bookingId, idempotencyKey, amount, method, now, PaymentStatus.DECLINED, null, declineReason);
    }

    public boolean isSuccessful() {
        return status == PaymentStatus.SUCCEEDED;
    }

    /** Checked before the gateway is asked to send money, and again when the refund is recorded. */
    public void ensureRefundable(Money refund) {
        if (status != PaymentStatus.SUCCEEDED) {
            throw new BusinessRuleViolationException("REFUND_NOT_ALLOWED",
                    "Payment " + id + " is " + status + "; only a successful payment can be refunded");
        }
        Guard.require(!refund.isGreaterThan(amount), "refund cannot exceed the amount paid");
    }

    public void recordRefund(Money refund, String refundReference) {
        ensureRefundable(refund);
        this.refundedAmount = refund;
        this.refundReference = Guard.notBlank(refundReference, "refundReference");
        this.status = refund.equals(amount) ? PaymentStatus.REFUNDED : PaymentStatus.PARTIALLY_REFUNDED;
    }

    public PaymentId id() {
        return id;
    }

    public BookingId bookingId() {
        return bookingId;
    }

    public String idempotencyKey() {
        return idempotencyKey;
    }

    public Money amount() {
        return amount;
    }

    public PaymentMethod method() {
        return method;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public PaymentStatus status() {
        return status;
    }

    public Optional<String> gatewayReference() {
        return Optional.ofNullable(gatewayReference);
    }

    public Optional<String> declineReason() {
        return Optional.ofNullable(declineReason);
    }

    public Money refundedAmount() {
        return refundedAmount;
    }

    public Optional<String> refundReference() {
        return Optional.ofNullable(refundReference);
    }
}
