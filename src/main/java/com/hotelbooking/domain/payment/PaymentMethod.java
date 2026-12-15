package com.hotelbooking.domain.payment;

/**
 * How a guest pays. A new method (net banking, pay-later, ...) is a new implementation of this interface;
 * the payment flow and the gateway contract do not change.
 */
public interface PaymentMethod {

    /** A short, stable name such as {@code CARD} or {@code UPI}. */
    String type();

    /** A non-sensitive identifier of the instrument, safe to store and show: a card token, UPI id or wallet account. */
    String reference();
}
