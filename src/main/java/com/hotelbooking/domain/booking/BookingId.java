package com.hotelbooking.domain.booking;

import com.hotelbooking.domain.common.Guard;

import java.util.UUID;

/** Identifies a booking. A dedicated type stops ids of different entities from being mixed up. */
public record BookingId(String value) {

    public BookingId {
        value = Guard.notBlank(value, "booking id");
    }

    public static BookingId newId() {
        return new BookingId(UUID.randomUUID().toString());
    }

    @Override
    public String toString() {
        return value;
    }
}
