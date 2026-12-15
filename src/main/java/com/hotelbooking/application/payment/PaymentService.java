package com.hotelbooking.application.payment;

import com.hotelbooking.application.port.LockManager;
import com.hotelbooking.application.port.PaymentGateway;
import com.hotelbooking.application.port.PaymentGateway.ChargeRequest;
import com.hotelbooking.application.port.PaymentGateway.ChargeResult;
import com.hotelbooking.domain.booking.Booking;
import com.hotelbooking.domain.booking.BookingId;
import com.hotelbooking.domain.booking.BookingRepository;
import com.hotelbooking.domain.common.Guard;
import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.payment.Payment;
import com.hotelbooking.domain.payment.PaymentMethod;
import com.hotelbooking.domain.payment.PaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;

/**
 * Takes payment for a booking. The payment outcome drives the booking: success confirms it, a decline
 * leaves it waiting so the guest can retry with another method before the hold runs out.
 *
 * <p>Every attempt for one booking runs under that booking's lock, so a double-clicked "Pay" button or a
 * retried request cannot charge twice. A request that repeats an earlier idempotency key gets the earlier
 * result back without calling the gateway again.
 */
@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentGateway paymentGateway;
    private final LockManager lockManager;
    private final Clock clock;

    public PaymentService(BookingRepository bookingRepository, PaymentRepository paymentRepository,
                          PaymentGateway paymentGateway, LockManager lockManager, Clock clock) {
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.paymentGateway = paymentGateway;
        this.lockManager = lockManager;
        this.clock = clock;
    }

    public PaymentResult pay(BookingId bookingId, String idempotencyKey, PaymentMethod method) {
        String key = Guard.notBlank(idempotencyKey, "Idempotency-Key");
        bookingRepository.getById(bookingId); // fail fast without creating a lock for an unknown id
        return lockManager.withLock(bookingId, () -> paymentRepository
                .findByBookingIdAndIdempotencyKey(bookingId, key)
                .map(earlierPayment -> new PaymentResult(earlierPayment, bookingRepository.getById(bookingId)))
                .orElseGet(() -> charge(bookingId, key, method)));
    }

    private PaymentResult charge(BookingId bookingId, String idempotencyKey, PaymentMethod method) {
        Booking booking = bookingRepository.getById(bookingId);
        Instant now = clock.instant();
        booking.ensurePayable(now);

        Money amount = booking.totalPrice();
        // Prefixed so a client key such as "refund" can never collide with the booking's refund key.
        String gatewayKey = "charge:" + bookingId + ":" + idempotencyKey;
        ChargeResult chargeResult = paymentGateway.charge(new ChargeRequest(gatewayKey, amount, method));
        Payment payment = chargeResult.approved()
                ? Payment.succeeded(bookingId, idempotencyKey, amount, method, chargeResult.gatewayReference(), now)
                : Payment.declined(bookingId, idempotencyKey, amount, method, chargeResult.declineReason(), now);
        paymentRepository.save(payment);

        if (payment.isSuccessful()) {
            // The 'now' checked above, not the time the gateway answered: a guest who started paying before the
            // hold ended is confirmed. The sweep cannot expire the booking meanwhile, because we hold its lock.
            booking.confirm(payment.id(), now);
            bookingRepository.save(booking);
        }
        log.info("Payment {} for booking {} via {}: {}", payment.id(), bookingId, method.type(), payment.status());
        return new PaymentResult(payment, booking);
    }
}
