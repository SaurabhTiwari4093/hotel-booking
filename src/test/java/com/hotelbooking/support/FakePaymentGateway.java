package com.hotelbooking.support;

import com.hotelbooking.application.port.PaymentGateway;
import com.hotelbooking.application.port.PaymentGatewayException;
import com.hotelbooking.domain.common.Money;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Behaves like a real gateway on idempotency: a repeated key gets the first charge or refund back. Counts every
 * charge call, so tests can prove the service calls the gateway only when it should, and records each distinct
 * refund. Can decline charges, and can time out after a charge or refund has already gone through.
 */
public final class FakePaymentGateway implements PaymentGateway {

    private final AtomicInteger chargeCalls = new AtomicInteger();
    private final AtomicInteger chargeSequence = new AtomicInteger();
    private final Map<String, ChargeResult> chargeResultsByIdempotencyKey = new ConcurrentHashMap<>();
    private final List<Money> refunds = new CopyOnWriteArrayList<>();
    private final Map<String, String> refundReferencesByIdempotencyKey = new ConcurrentHashMap<>();
    private volatile boolean declineCharges;
    private volatile boolean timeOutAfterNextCharge;
    private volatile boolean timeOutAfterNextRefund;

    @Override
    public ChargeResult charge(ChargeRequest request) {
        chargeCalls.incrementAndGet();
        ChargeResult result = chargeResultsByIdempotencyKey.computeIfAbsent(request.idempotencyKey(), key ->
                declineCharges
                        ? ChargeResult.declined("Insufficient funds")
                        : ChargeResult.approved("charge-" + chargeSequence.incrementAndGet()));
        if (timeOutAfterNextCharge) {
            timeOutAfterNextCharge = false;
            throw new PaymentGatewayException("Gateway timed out", null);
        }
        return result;
    }

    @Override
    public String refund(String idempotencyKey, String chargeReference, Money amount) {
        String refundReference = refundReferencesByIdempotencyKey.computeIfAbsent(idempotencyKey, key -> {
            refunds.add(amount);
            return "refund-" + refunds.size();
        });
        if (timeOutAfterNextRefund) {
            timeOutAfterNextRefund = false;
            throw new PaymentGatewayException("Gateway timed out", null);
        }
        return refundReference;
    }

    public void declineCharges() {
        declineCharges = true;
    }

    public void approveCharges() {
        declineCharges = false;
    }

    /** The next charge goes through at the gateway, but the caller sees a timeout. */
    public void timeOutAfterNextCharge() {
        timeOutAfterNextCharge = true;
    }

    /** The next refund goes through at the gateway, but the caller sees a timeout. */
    public void timeOutAfterNextRefund() {
        timeOutAfterNextRefund = true;
    }

    /** How many times the service called {@link #charge}, including calls the gateway answered from its cache. */
    public int chargeCount() {
        return chargeCalls.get();
    }

    public List<Money> refunds() {
        return List.copyOf(refunds);
    }
}
