package com.hotelbooking.application.payment;

import com.hotelbooking.application.port.PaymentGatewayException;
import com.hotelbooking.domain.booking.Booking;
import com.hotelbooking.domain.booking.BookingHoldExpiredException;
import com.hotelbooking.domain.booking.BookingStatus;
import com.hotelbooking.domain.booking.InvalidBookingStateException;
import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.payment.CardPayment;
import com.hotelbooking.domain.payment.PaymentMethod;
import com.hotelbooking.domain.payment.PaymentStatus;
import com.hotelbooking.domain.payment.UpiPayment;
import com.hotelbooking.domain.payment.WalletPayment;
import com.hotelbooking.domain.property.Property;
import com.hotelbooking.support.TestBookingSystem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import static com.hotelbooking.support.TestBookingSystem.HOLD_DURATION;
import static com.hotelbooking.support.TestBookingSystem.stay;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentServiceTest {

    private static final PaymentMethod UPI = new UpiPayment("asha@okbank");

    private final TestBookingSystem system = new TestBookingSystem();
    private final PaymentService paymentService = system.paymentService;
    private Booking booking;

    @BeforeEach
    void bookARoom() {
        Property homestay = system.onboardSingleRoomHomestay();
        booking = system.book(homestay, stay(6, 2));
    }

    @Test
    void aSuccessfulPaymentConfirmsTheBooking() {
        PaymentResult result = paymentService.pay(booking.id(), "key-1", UPI);

        assertThat(result.payment().status()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(result.payment().amount()).isEqualTo(Money.of(4000));
        assertThat(result.booking().status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(result.booking().paymentId()).contains(result.payment().id());
    }

    @Test
    void everyPaymentMethodGoesThroughTheSameFlow() {
        List<PaymentMethod> methods = List.of(new CardPayment("tok_4242"), UPI, new WalletPayment("PAYTM", "98450"));
        // Declines keep the booking payable, so every method can be tried against it.
        system.paymentGateway.declineCharges();

        methods.forEach(method -> assertThat(paymentService.pay(booking.id(), method.type(), method).payment().method())
                .isEqualTo(method));
        assertThat(system.paymentGateway.chargeCount()).isEqualTo(methods.size());
    }

    @Test
    void aDeclinedPaymentLeavesTheBookingWaitingSoTheGuestCanRetry() {
        system.paymentGateway.declineCharges();
        PaymentResult declined = paymentService.pay(booking.id(), "key-1", UPI);

        assertThat(declined.payment().status()).isEqualTo(PaymentStatus.DECLINED);
        assertThat(declined.booking().status()).isEqualTo(BookingStatus.PENDING_PAYMENT);

        system.paymentGateway.approveCharges();
        PaymentResult retried = paymentService.pay(booking.id(), "key-2", new CardPayment("tok_4242"));

        assertThat(retried.booking().status()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void repeatingAnIdempotencyKeyReturnsTheFirstResultWithoutChargingAgain() {
        PaymentResult first = paymentService.pay(booking.id(), "key-1", UPI);
        PaymentResult repeated = paymentService.pay(booking.id(), "key-1", UPI);

        assertThat(repeated.payment().id()).isEqualTo(first.payment().id());
        assertThat(system.paymentGateway.chargeCount()).isEqualTo(1);
    }

    @Test
    void aRepeatedKeyAfterADeclineReturnsTheDecline() {
        system.paymentGateway.declineCharges();
        paymentService.pay(booking.id(), "key-1", UPI);
        system.paymentGateway.approveCharges();

        PaymentResult repeated = paymentService.pay(booking.id(), "key-1", UPI);

        assertThat(repeated.payment().status()).isEqualTo(PaymentStatus.DECLINED);
        assertThat(system.paymentGateway.chargeCount()).isEqualTo(1);
    }

    @Test
    void aConfirmedBookingCannotBePaidAgainWithANewKey() {
        paymentService.pay(booking.id(), "key-1", UPI);

        assertThatThrownBy(() -> paymentService.pay(booking.id(), "key-2", UPI))
                .isInstanceOf(InvalidBookingStateException.class);
        assertThat(system.paymentGateway.chargeCount()).isEqualTo(1);
    }

    @Test
    @Timeout(value = 5, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void simultaneousPaymentsForOneBookingChargeOnlyOnce() throws Exception {
        CountDownLatch startTogether = new CountDownLatch(1);
        int attempts = 10;
        try (ExecutorService executor = Executors.newFixedThreadPool(attempts)) {
            List<Future<?>> results = IntStream.range(0, attempts)
                    .<Future<?>>mapToObj(attempt -> executor.submit(() -> {
                        startTogether.await();
                        return paymentService.pay(booking.id(), "key-" + attempt, UPI);
                    }))
                    .toList();
            startTogether.countDown();
            for (Future<?> result : results) {
                try {
                    result.get();
                } catch (ExecutionException expectedForAllButOne) {
                    assertThat(expectedForAllButOne.getCause()).isInstanceOf(InvalidBookingStateException.class);
                }
            }
        }

        assertThat(system.paymentGateway.chargeCount()).isEqualTo(1);
    }

    @Test
    void aRetryWithTheSameKeyAfterAGatewayTimeoutConfirmsWithoutASecondCharge() {
        system.paymentGateway.timeOutAfterNextCharge();
        assertThatThrownBy(() -> paymentService.pay(booking.id(), "key-1", UPI))
                .isInstanceOf(PaymentGatewayException.class);
        assertThat(system.bookingService.getBooking(booking.id()).status()).isEqualTo(BookingStatus.PENDING_PAYMENT);

        PaymentResult retried = paymentService.pay(booking.id(), "key-1", UPI);

        assertThat(retried.booking().status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(retried.payment().gatewayReference()).contains("charge-1");
    }

    @Test
    void aBookingCannotBePaidAfterItsHoldEnds() {
        system.clock.advance(HOLD_DURATION);

        assertThatThrownBy(() -> paymentService.pay(booking.id(), "key-1", UPI))
                .isInstanceOf(BookingHoldExpiredException.class);
        assertThat(system.paymentGateway.chargeCount()).isZero();
    }

    @Test
    void twoBookingsMayUseTheSameIdempotencyKeyAndAreEachCharged() {
        Booking otherBooking = system.book(system.onboardSingleRoomHomestay(), stay(6, 2));

        PaymentResult first = paymentService.pay(booking.id(), "key-1", UPI);
        PaymentResult other = paymentService.pay(otherBooking.id(), "key-1", UPI);

        assertThat(other.booking().status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(other.payment().gatewayReference()).isNotEqualTo(first.payment().gatewayReference());
    }

    @Test
    @Timeout(value = 5, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void simultaneousRetriesWithOneIdempotencyKeyAllGetTheSamePayment() throws Exception {
        CountDownLatch startTogether = new CountDownLatch(1);
        int attempts = 10;
        List<PaymentResult> results = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(attempts)) {
            List<Future<PaymentResult>> futures = IntStream.range(0, attempts)
                    .mapToObj(attempt -> executor.submit(() -> {
                        startTogether.await();
                        return paymentService.pay(booking.id(), "key-1", UPI);
                    }))
                    .toList();
            startTogether.countDown();
            for (Future<PaymentResult> future : futures) {
                results.add(future.get());
            }
        }

        assertThat(results).extracting(result -> result.payment().id()).containsOnly(results.getFirst().payment().id());
        assertThat(system.paymentGateway.chargeCount()).isEqualTo(1);
    }
}
