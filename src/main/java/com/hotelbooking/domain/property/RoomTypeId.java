package com.hotelbooking.domain.property;

import com.hotelbooking.domain.common.Guard;

import java.util.UUID;

/** Identifies a room type. A dedicated type stops ids of different entities from being mixed up. */
public record RoomTypeId(String value) {

    public RoomTypeId {
        value = Guard.notBlank(value, "room type id");
    }

    public static RoomTypeId newId() {
        return new RoomTypeId(UUID.randomUUID().toString());
    }

    @Override
    public String toString() {
        return value;
    }
}
