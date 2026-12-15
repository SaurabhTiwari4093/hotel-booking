package com.hotelbooking.domain.payment;

import com.hotelbooking.domain.common.Guard;

import java.util.UUID;

/** Identifies a payment. A dedicated type stops ids of different entities from being mixed up. */
public record PaymentId(String value) {

    public PaymentId {
        value = Guard.notBlank(value, "payment id");
    }

    public static PaymentId newId() {
        return new PaymentId(UUID.randomUUID().toString());
    }

    @Override
    public String toString() {
        return value;
    }
}
