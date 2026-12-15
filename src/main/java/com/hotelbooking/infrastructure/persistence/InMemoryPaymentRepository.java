package com.hotelbooking.infrastructure.persistence;

import com.hotelbooking.domain.booking.BookingId;
import com.hotelbooking.domain.payment.Payment;
import com.hotelbooking.domain.payment.PaymentId;
import com.hotelbooking.domain.payment.PaymentRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class InMemoryPaymentRepository extends InMemoryRepository<PaymentId, Payment> implements PaymentRepository {

    public InMemoryPaymentRepository() {
        super(Payment::id);
    }

    @Override
    public Optional<Payment> findByBookingIdAndIdempotencyKey(BookingId bookingId, String idempotencyKey) {
        return all()
                .filter(payment -> payment.bookingId().equals(bookingId))
                .filter(payment -> payment.idempotencyKey().equals(idempotencyKey))
                .findFirst();
    }
}
