package com.hotelbooking.api.property;

import com.hotelbooking.domain.property.Amenity;
import com.hotelbooking.domain.property.Property;
import com.hotelbooking.domain.property.RoomType;

import java.math.BigDecimal;
import java.util.List;

public record PropertyResponse(
        String id,
        String ownerId,
        String name,
        LocationResponse location,
        int starRating,
        List<Amenity> amenities,
        List<RoomTypeResponse> roomTypes) {

    public record LocationResponse(String city, String locality, String addressLine) {
    }

    public record RoomTypeResponse(String id, String name, int capacity, int totalRooms, BigDecimal nightlyRate) {

        static RoomTypeResponse from(RoomType roomType) {
            return new RoomTypeResponse(roomType.id().value(), roomType.name(), roomType.capacity(),
                    roomType.totalRooms(), roomType.nightlyRate().amount());
        }
    }

    public static PropertyResponse from(Property property) {
        return new PropertyResponse(
                property.id().value(),
                property.ownerId().value(),
                property.name(),
                new LocationResponse(property.location().city(), property.location().locality(),
                        property.location().addressLine()),
                property.starRating().stars(),
                property.amenities().stream().sorted().toList(),
                property.roomTypes().stream().map(RoomTypeResponse::from).toList());
    }
}
