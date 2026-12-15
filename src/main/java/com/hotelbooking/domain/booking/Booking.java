package com.hotelbooking.domain.booking;

import com.hotelbooking.domain.common.BusinessRuleViolationException;
import com.hotelbooking.domain.common.Guard;
import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.common.StayDates;
import com.hotelbooking.domain.payment.PaymentId;
import com.hotelbooking.domain.property.PropertyId;
import com.hotelbooking.domain.property.RoomTypeId;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

/**
 * One room of one room type for a stay. A new booking holds its room for a limited time while the
 * guest pays; every change of status goes through {@link BookingStatus#canMoveTo}.
 */
public final class Booking {

    private final BookingId id;
    private final PropertyId propertyId;
    private final RoomTypeId roomTypeId;
    private final String guestName;
    private final int guests;
    private final StayDates stay;
    private final Money totalPrice;
    private final Instant createdAt;
    private final Instant holdExpiresAt;
    private PaymentId paymentId;
    private LocalDate cancellationRequestedOn;
    private Money refundAmount;
    /**
     * Written last by every change and volatile, so a reader without the booking lock (GET /bookings/{id})
     * that sees the new status also sees the paymentId or refundAmount written just before it.
     */
    private volatile BookingStatus status;

    private Booking(BookingId id, PropertyId propertyId, RoomTypeId roomTypeId, String guestName, int guests,
                    StayDates stay, Money totalPrice, Instant createdAt, Instant holdExpiresAt) {
        this.id = id;
        this.propertyId = Guard.notNull(propertyId, "property id");
        this.roomTypeId = Guard.notNull(roomTypeId, "room type id");
        this.guestName = Guard.notBlank(guestName, "guestName");
        this.guests = Guard.positive(guests, "guests");
        this.stay = Guard.notNull(stay, "stay");
        this.totalPrice = Guard.notNull(totalPrice, "totalPrice");
        this.createdAt = createdAt;
        this.holdExpiresAt = holdExpiresAt;
        this.status = BookingStatus.PENDING_PAYMENT;
    }

    /** Creates a booking that holds its room until {@code now + holdDuration}, waiting for payment. */
    public static Booking hold(PropertyId propertyId, RoomTypeId roomTypeId, String guestName, int guests,
                               StayDates stay, Money totalPrice, Instant now, Duration holdDuration) {
        return new Booking(BookingId.newId(), propertyId, roomTypeId, guestName, guests, stay, totalPrice,
                now, now.plus(holdDuration));
    }

    /**
     * Throws unless the booking can be paid now. An expired hold gives the same answer whether or not the
     * expiry sweep has reached the booking yet.
     */
    public void ensurePayable(Instant now) {
        ensureHoldNotExpired(now);
        ensureCanMoveTo(BookingStatus.CONFIRMED);
    }

    public void confirm(PaymentId paymentId, Instant now) {
        ensurePayable(now);
        this.paymentId = Guard.notNull(paymentId, "payment id");
        status = BookingStatus.CONFIRMED;
    }

    public boolean isHoldExpired(Instant now) {
        return status == BookingStatus.PENDING_PAYMENT && !now.isBefore(holdExpiresAt);
    }

    public void expire(Instant now) {
        ensureCanMoveTo(BookingStatus.EXPIRED);
        if (!isHoldExpired(now)) {
            throw new BusinessRuleViolationException("HOLD_STILL_ACTIVE",
                    "Booking " + id + " is held for payment until " + holdExpiresAt);
        }
        status = BookingStatus.EXPIRED;
    }

    /**
     * Records the guest's decision to cancel and returns the date the refund is judged on.
     * <ul>
     *   <li>A paid booking can be cancelled up to the day before check-in. It moves to CANCELLING until its
     *       refund is sent, so the cancellation is final and visible even if the refund fails. A retry, on any
     *       later day, completes the refund judged on the first attempt's date.</li>
     *   <li>An unpaid hold can be let go at any time while it lasts; there is nothing to refund.</li>
     * </ul>
     */
    public LocalDate startCancellation(LocalDate today, Instant now) {
        if (status == BookingStatus.CANCELLING) {
            return cancellationRequestedOn;
        }
        ensureHoldNotExpired(now);
        if (status == BookingStatus.CONFIRMED) {
            if (!today.isBefore(stay.checkIn())) {
                throw new BusinessRuleViolationException("CANCELLATION_WINDOW_CLOSED",
                        "Booking " + id + " can only be cancelled before its check-in date " + stay.checkIn());
            }
            ensureCanMoveTo(BookingStatus.CANCELLING);
            cancellationRequestedOn = today;
            status = BookingStatus.CANCELLING;
        } else {
            ensureCanMoveTo(BookingStatus.CANCELLED);
            cancellationRequestedOn = today;
        }
        return today;
    }

    /** Completes the cancellation that {@link #startCancellation} began, recording the refund. */
    public void cancel(Money refundAmount) {
        if (cancellationRequestedOn == null) {
            throw new IllegalStateException("Booking " + id + ": startCancellation must come before cancel");
        }
        ensureCanMoveTo(BookingStatus.CANCELLED);
        Guard.require(!refundAmount.isGreaterThan(totalPrice), "refund cannot exceed the booking price");
        this.refundAmount = refundAmount;
        status = BookingStatus.CANCELLED;
    }

    /** An unpaid booking whose hold has run out counts as expired even before the sweep has marked it. */
    private void ensureHoldNotExpired(Instant now) {
        if (status == BookingStatus.EXPIRED || isHoldExpired(now)) {
            throw new BookingHoldExpiredException(id, holdExpiresAt);
        }
    }

    private void ensureCanMoveTo(BookingStatus next) {
        if (!status.canMoveTo(next)) {
            throw new InvalidBookingStateException(id, status, next);
        }
    }

    public BookingId id() {
        return id;
    }

    public PropertyId propertyId() {
        return propertyId;
    }

    public RoomTypeId roomTypeId() {
        return roomTypeId;
    }

    public String guestName() {
        return guestName;
    }

    public int guests() {
        return guests;
    }

    public StayDates stay() {
        return stay;
    }

    public Money totalPrice() {
        return totalPrice;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant holdExpiresAt() {
        return holdExpiresAt;
    }

    public BookingStatus status() {
        return status;
    }

    public Optional<PaymentId> paymentId() {
        return Optional.ofNullable(paymentId);
    }

    public Optional<Money> refundAmount() {
        return Optional.ofNullable(refundAmount);
    }
}
