package com.hotelbooking.domain.payment;

import com.hotelbooking.domain.booking.BookingId;
import com.hotelbooking.domain.common.NotFoundException;

import java.util.Optional;

public interface PaymentRepository {

    Payment save(Payment payment);

    Optional<Payment> findById(PaymentId paymentId);

    /** Idempotency keys are scoped to a booking, so two bookings may use the same key safely. */
    Optional<Payment> findByBookingIdAndIdempotencyKey(BookingId bookingId, String idempotencyKey);

    default Payment getById(PaymentId paymentId) {
        return findById(paymentId).orElseThrow(() -> new NotFoundException("Payment", paymentId));
    }
}
