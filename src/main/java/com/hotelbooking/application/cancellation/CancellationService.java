package com.hotelbooking.application.cancellation;

import com.hotelbooking.application.inventory.InventoryService;
import com.hotelbooking.application.port.LockManager;
import com.hotelbooking.application.port.PaymentGateway;
import com.hotelbooking.domain.booking.Booking;
import com.hotelbooking.domain.booking.BookingId;
import com.hotelbooking.domain.booking.BookingRepository;
import com.hotelbooking.domain.cancellation.CancellationPolicy;
import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.payment.Payment;
import com.hotelbooking.domain.payment.PaymentId;
import com.hotelbooking.domain.payment.PaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Cancels a booking, refunds what the cancellation policy allows and puts the room back on sale.
 * A paid booking first moves to CANCELLING, which is saved before the refund goes out: if the gateway fails, the
 * cancellation stands and the guest can simply try again. A retry after a timeout is safe even if the first
 * refund went through:
 * <ul>
 *   <li>the booking keeps the first attempt's date, so the policy gives the same amount on any later day;</li>
 *   <li>a booking is cancelled at most once, so the refund's idempotency key is derived from the booking id,
 *       and the gateway answers the retry with the first refund instead of sending a second one.</li>
 * </ul>
 */
@Service
public class CancellationService {

    private static final Logger log = LoggerFactory.getLogger(CancellationService.class);

    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final InventoryService inventoryService;
    private final CancellationPolicy cancellationPolicy;
    private final PaymentGateway paymentGateway;
    private final LockManager lockManager;
    private final Clock clock;

    public CancellationService(BookingRepository bookingRepository, PaymentRepository paymentRepository,
                               InventoryService inventoryService, CancellationPolicy cancellationPolicy,
                               PaymentGateway paymentGateway, LockManager lockManager, Clock clock) {
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.inventoryService = inventoryService;
        this.cancellationPolicy = cancellationPolicy;
        this.paymentGateway = paymentGateway;
        this.lockManager = lockManager;
        this.clock = clock;
    }

    public Booking cancel(BookingId bookingId) {
        bookingRepository.getById(bookingId); // fail fast without creating a lock for an unknown id
        return lockManager.withLock(bookingId, () -> {
            Booking booking = bookingRepository.getById(bookingId);
            LocalDate cancellationDate = booking.startCancellation(LocalDate.now(clock), clock.instant());
            bookingRepository.save(booking); // CANCELLING and its date must outlive a failed refund, for the retry

            Money refund = booking.paymentId()
                    .map(paymentId -> refundPayment(paymentId, booking, cancellationDate))
                    .orElse(Money.ZERO);
            booking.cancel(refund);
            // No transaction: saving before releasing means a failure here leaks a room rather than selling it twice.
            bookingRepository.save(booking);
            inventoryService.release(booking.roomTypeId(), booking.stay());

            log.info("Booking {} cancelled with refund {}", bookingId, refund);
            return booking;
        });
    }

    private Money refundPayment(PaymentId paymentId, Booking booking, LocalDate cancellationDate) {
        Payment payment = paymentRepository.getById(paymentId);
        if (payment.refundReference().isPresent()) {
            // An earlier attempt recorded the refund but failed before the booking was saved: finish with it.
            return payment.refundedAmount();
        }
        Money refund = cancellationPolicy.refundFor(booking, cancellationDate);
        if (refund.isZero()) {
            return refund;
        }
        payment.ensureRefundable(refund);
        String refundReference = paymentGateway.refund(
                "refund:" + booking.id(), payment.gatewayReference().orElseThrow(), refund);
        payment.recordRefund(refund, refundReference);
        paymentRepository.save(payment);
        return refund;
    }
}
