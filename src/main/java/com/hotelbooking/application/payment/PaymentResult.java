package com.hotelbooking.application.payment;

import com.hotelbooking.domain.booking.Booking;
import com.hotelbooking.domain.payment.Payment;

/** The payment attempt and the booking as it stands after it. */
public record PaymentResult(Payment payment, Booking booking) {
}
