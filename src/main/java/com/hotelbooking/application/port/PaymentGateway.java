package com.hotelbooking.application.port;

import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.payment.PaymentMethod;

/**
 * The external payment provider. Modelled on an aggregator (Razorpay, Juspay and the like) that accepts
 * cards, UPI and wallets behind one API, so every {@link PaymentMethod} goes through this one contract.
 */
public interface PaymentGateway {

    /**
     * Charges the payment method. A decline is a normal outcome and comes back as a result; an outage or
     * timeout is thrown as {@link PaymentGatewayException}. The gateway treats repeated calls with the same
     * idempotency key as one charge.
     */
    ChargeResult charge(ChargeRequest request);

    /**
     * Refunds part or all of a successful charge and returns the gateway's refund reference. Like a charge,
     * a repeated idempotency key is one refund, so retrying after a timeout cannot send the money twice.
     */
    String refund(String idempotencyKey, String chargeReference, Money amount);

    record ChargeRequest(String idempotencyKey, Money amount, PaymentMethod method) {
    }

    record ChargeResult(boolean approved, String gatewayReference, String declineReason) {

        public static ChargeResult approved(String gatewayReference) {
            return new ChargeResult(true, gatewayReference, null);
        }

        public static ChargeResult declined(String declineReason) {
            return new ChargeResult(false, null, declineReason);
        }
    }
}
