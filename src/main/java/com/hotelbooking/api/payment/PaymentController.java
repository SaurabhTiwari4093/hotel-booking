package com.hotelbooking.api.payment;

import com.hotelbooking.application.payment.PaymentService;
import com.hotelbooking.domain.booking.BookingId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bookings/{bookingId}/payments")
@Tag(name = "Bookings")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    /** Answers 200 with the outcome, including a decline: the call is an attempt, and a replay returns the same payment. */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Pay for a booking. Success confirms it; a decline leaves it waiting for another attempt")
    public PaymentResponse pay(
            @PathVariable String bookingId,
            @Parameter(description = "Unique per payment attempt. Repeating a key returns that payment without charging again")
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody PayBookingRequest request) {
        return PaymentResponse.from(
                paymentService.pay(new BookingId(bookingId), idempotencyKey, request.method().toPaymentMethod()));
    }
}
