package com.hotelbooking.application.property;

import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.property.Amenity;
import com.hotelbooking.domain.property.Location;
import com.hotelbooking.domain.property.OwnerId;
import com.hotelbooking.domain.property.RoomType;
import com.hotelbooking.domain.property.RoomTypeId;

import java.util.List;
import java.util.Set;

public record AddPropertyCommand(
        OwnerId ownerId,
        String name,
        Location location,
        int starRating,
        Set<Amenity> amenities,
        List<NewRoomType> roomTypes) {

    public AddPropertyCommand {
        roomTypes = roomTypes == null ? List.of() : List.copyOf(roomTypes);
    }

    public record NewRoomType(String name, int capacity, int totalRooms, Money nightlyRate) {

        RoomType toRoomType() {
            return new RoomType(RoomTypeId.newId(), name, capacity, totalRooms, nightlyRate);
        }
    }
}
