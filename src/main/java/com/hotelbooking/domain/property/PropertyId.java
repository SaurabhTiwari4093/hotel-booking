package com.hotelbooking.domain.property;

import com.hotelbooking.domain.common.Guard;

import java.util.UUID;

/** Identifies a property. A dedicated type stops ids of different entities from being mixed up. */
public record PropertyId(String value) {

    public PropertyId {
        value = Guard.notBlank(value, "property id");
    }

    public static PropertyId newId() {
        return new PropertyId(UUID.randomUUID().toString());
    }

    @Override
    public String toString() {
        return value;
    }
}
