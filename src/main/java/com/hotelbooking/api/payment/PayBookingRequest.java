package com.hotelbooking.api.payment;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record PayBookingRequest(@NotNull @Valid PaymentMethodRequest method) {
}
