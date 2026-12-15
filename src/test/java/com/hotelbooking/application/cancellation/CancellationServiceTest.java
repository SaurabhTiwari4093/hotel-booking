package com.hotelbooking.application.cancellation;

import com.hotelbooking.application.port.PaymentGatewayException;
import com.hotelbooking.domain.booking.Booking;
import com.hotelbooking.domain.booking.BookingStatus;
import com.hotelbooking.domain.booking.InvalidBookingStateException;
import com.hotelbooking.domain.cancellation.NonRefundableCancellationPolicy;
import com.hotelbooking.domain.common.BusinessRuleViolationException;
import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.common.StayDates;
import com.hotelbooking.domain.payment.Payment;
import com.hotelbooking.domain.payment.PaymentStatus;
import com.hotelbooking.domain.property.Property;
import com.hotelbooking.domain.search.SearchCriteria;
import com.hotelbooking.support.TestBookingSystem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.Semaphore;

import static com.hotelbooking.support.TestBookingSystem.stay;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CancellationServiceTest {

    /** Check-in five days after today, 2 nights at 2000. */
    private static final StayDates STAY = stay(5, 2);

    private final TestBookingSystem system = new TestBookingSystem();
    private Property homestay;
    private Booking booking;

    @BeforeEach
    void bookAndPay() {
        homestay = system.onboardSingleRoomHomestay();
        booking = system.book(homestay, STAY);
        system.pay(booking);
    }

    @Test
    void cancellingEarlyRefundsInFullAndPutsTheRoomBackOnSale() {
        Booking cancelled = system.cancellationService.cancel(booking.id());

        assertThat(cancelled.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(cancelled.refundAmount()).contains(Money.of(4000));
        assertThat(system.paymentGateway.refunds()).containsExactly(Money.of(4000));
        Payment payment = system.paymentRepository.getById(cancelled.paymentId().orElseThrow());
        assertThat(payment.status()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(payment.refundReference()).contains("refund-1");
        assertThat(system.searchService.search(new SearchCriteria("Bengaluru", STAY, 2, List.of())))
                .extracting(match -> match.property().name())
                .containsExactly("Green Leaf Homestay");
    }

    @Test
    void cancellingTheDayBeforeCheckInRefundsHalf() {
        system.clock.advance(Duration.ofDays(4));

        Booking cancelled = system.cancellationService.cancel(booking.id());

        assertThat(cancelled.refundAmount()).contains(Money.of(2000));
        assertThat(system.paymentRepository.getById(cancelled.paymentId().orElseThrow()).status())
                .isEqualTo(PaymentStatus.PARTIALLY_REFUNDED);
    }

    @Test
    void cancellingAnUnpaidBookingRefundsNothingButFreesTheRoom() {
        Booking unpaid = system.book(homestay, stay(10, 1));

        Booking cancelled = system.cancellationService.cancel(unpaid.id());

        assertThat(cancelled.refundAmount()).contains(Money.ZERO);
        assertThat(system.paymentGateway.refunds()).isEmpty();
        assertThat(system.availableRooms(homestay, stay(10, 1))).isEqualTo(1);
    }

    @Test
    void aBookingCanBeCancelledOnlyOnce() {
        system.cancellationService.cancel(booking.id());

        assertThatThrownBy(() -> system.cancellationService.cancel(booking.id()))
                .isInstanceOf(InvalidBookingStateException.class);
        assertThat(system.paymentGateway.refunds()).hasSize(1);
    }

    @Test
    void aBookingCannotBeCancelledOnItsCheckInDay() {
        system.clock.advance(Duration.ofDays(5));

        assertThatThrownBy(() -> system.cancellationService.cancel(booking.id()))
                .isInstanceOf(BusinessRuleViolationException.class)
                .extracting("errorCode").isEqualTo("CANCELLATION_WINDOW_CLOSED");
    }

    @Test
    void aRefundTimeoutLeavesTheCancellationStandingAndTheRetryDoesNotRefundTwice() {
        system.paymentGateway.timeOutAfterNextRefund();

        assertThatThrownBy(() -> system.cancellationService.cancel(booking.id()))
                .isInstanceOf(PaymentGatewayException.class);
        assertThat(system.bookingService.getBooking(booking.id()).status()).isEqualTo(BookingStatus.CANCELLING);
        assertThat(system.availableRooms(homestay, STAY)).isZero();

        Booking cancelled = system.cancellationService.cancel(booking.id());

        assertThat(cancelled.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(system.paymentGateway.refunds()).containsExactly(Money.of(4000));
        assertThat(system.availableRooms(homestay, STAY)).isEqualTo(1);
    }

    @Test
    void aRetryOnALaterDayRecordsTheRefundTheGatewayAlreadySent() {
        system.clock.advance(Duration.ofDays(3)); // two days before check-in: a full refund
        system.paymentGateway.timeOutAfterNextRefund();
        assertThatThrownBy(() -> system.cancellationService.cancel(booking.id()))
                .isInstanceOf(PaymentGatewayException.class);

        system.clock.advance(Duration.ofDays(2)); // check-in day: the window has closed since
        Booking cancelled = system.cancellationService.cancel(booking.id());

        assertThat(cancelled.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(cancelled.refundAmount()).contains(Money.of(4000));
        assertThat(system.paymentGateway.refunds()).containsExactly(Money.of(4000));
        assertThat(system.paymentRepository.getById(cancelled.paymentId().orElseThrow()).status())
                .isEqualTo(PaymentStatus.REFUNDED);
    }

    @Test
    void theCancellationPolicyIsPluggable() {
        var nonRefundable = new TestBookingSystem(new NonRefundableCancellationPolicy());
        Booking paid = nonRefundable.book(nonRefundable.onboardSingleRoomHomestay(), STAY);
        nonRefundable.pay(paid);

        Booking cancelled = nonRefundable.cancellationService.cancel(paid.id());

        assertThat(cancelled.refundAmount()).contains(Money.ZERO);
        assertThat(nonRefundable.paymentGateway.refunds()).isEmpty();
    }

    @Test
    void eachCancelledBookingGetsItsOwnRefund() {
        Booking laterStay = system.book(homestay, stay(10, 1));
        system.pay(laterStay);

        system.cancellationService.cancel(booking.id());
        system.cancellationService.cancel(laterStay.id());

        assertThat(system.paymentGateway.refunds()).containsExactly(Money.of(4000), Money.of(2000));
    }

    @Test
    void aRetryAfterTheRefundWasRecordedFinishesWithoutRefundingAgain() {
        // An earlier attempt recorded this refund on the payment, then failed before the booking was saved.
        Payment payment = system.paymentRepository.getById(
                system.bookingService.getBooking(booking.id()).paymentId().orElseThrow());
        payment.recordRefund(Money.of(4000), "refund-earlier");

        Booking cancelled = system.cancellationService.cancel(booking.id());

        assertThat(cancelled.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(cancelled.refundAmount()).contains(Money.of(4000));
        assertThat(system.paymentGateway.refunds()).isEmpty();
        assertThat(system.availableRooms(homestay, STAY)).isEqualTo(1);
    }

    /** Runs in its own thread so that a cancellation stuck on the lock fails the test instead of hanging the build. */
    @Test
    @Timeout(value = 5, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void aCancellationWaitsForAPaymentInFlightAndThenRefundsIt() throws Exception {
        Booking unpaid = system.book(homestay, stay(10, 1));
        // Another thread holds the booking's lock and pays once the gateway responds, as a slow payment would.
        CountDownLatch lockTaken = new CountDownLatch(1);
        Semaphore gatewayResponds = new Semaphore(0);
        Thread payment = Thread.ofPlatform().start(() -> system.lockManager.withLock(unpaid.id(), () -> {
            lockTaken.countDown();
            gatewayResponds.acquireUninterruptibly();
            system.pay(unpaid);
        }));
        lockTaken.await();

        FutureTask<Booking> cancellation = new FutureTask<>(() -> system.cancellationService.cancel(unpaid.id()));
        Thread cancelling = Thread.ofPlatform().start(cancellation);
        while (cancelling.getState() != Thread.State.WAITING && !cancellation.isDone()) {
            Thread.onSpinWait();
        }
        gatewayResponds.release();
        payment.join();

        assertThat(cancellation.get().refundAmount()).contains(Money.of(2000));
        assertThat(system.paymentGateway.refunds()).containsExactly(Money.of(2000));
    }

    @Test
    void anUnpaidHoldForTonightCanBeReleased() {
        StayDates tonight = stay(0, 1);
        Booking hold = system.book(homestay, tonight);

        Booking cancelled = system.cancellationService.cancel(hold.id());

        assertThat(cancelled.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(system.availableRooms(homestay, tonight)).isEqualTo(1);
    }
}
