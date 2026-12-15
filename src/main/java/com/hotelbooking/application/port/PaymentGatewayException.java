package com.hotelbooking.application.port;

/** The payment provider could not be reached or failed to answer. Safe to retry with the same idempotency key. */
public class PaymentGatewayException extends RuntimeException {

    public PaymentGatewayException(String message, Throwable cause) {
        super(message, cause);
    }
}
