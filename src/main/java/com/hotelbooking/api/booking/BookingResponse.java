package com.hotelbooking.api.booking;

import com.hotelbooking.domain.booking.Booking;
import com.hotelbooking.domain.booking.BookingStatus;
import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.payment.PaymentId;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** {@code paymentId} is set once the booking is paid; {@code refundAmount} once it is cancelled. */
public record BookingResponse(
        String id,
        String propertyId,
        String roomTypeId,
        String guestName,
        int guests,
        LocalDate checkIn,
        LocalDate checkOut,
        int nights,
        BigDecimal totalPrice,
        BookingStatus status,
        Instant createdAt,
        Instant holdExpiresAt,
        String paymentId,
        BigDecimal refundAmount) {

    public static BookingResponse from(Booking booking) {
        return new BookingResponse(
                booking.id().value(),
                booking.propertyId().value(),
                booking.roomTypeId().value(),
                booking.guestName(),
                booking.guests(),
                booking.stay().checkIn(),
                booking.stay().checkOut(),
                booking.stay().numberOfNights(),
                booking.totalPrice().amount(),
                booking.status(),
                booking.createdAt(),
                booking.holdExpiresAt(),
                booking.paymentId().map(PaymentId::value).orElse(null),
                booking.refundAmount().map(Money::amount).orElse(null));
    }
}
