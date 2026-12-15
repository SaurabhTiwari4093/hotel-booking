package com.hotelbooking.domain.property;

import com.hotelbooking.domain.common.Guard;

import java.util.UUID;

/** Identifies an owner account. A dedicated type stops ids of different entities from being mixed up. */
public record OwnerId(String value) {

    public OwnerId {
        value = Guard.notBlank(value, "owner id");
    }

    public static OwnerId newId() {
        return new OwnerId(UUID.randomUUID().toString());
    }

    @Override
    public String toString() {
        return value;
    }
}
