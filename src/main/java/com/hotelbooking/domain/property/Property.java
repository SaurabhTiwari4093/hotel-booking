package com.hotelbooking.domain.property;

import com.hotelbooking.domain.common.Guard;
import com.hotelbooking.domain.common.NotFoundException;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * A hotel, homestay or other property listed on the platform. Every property belongs to exactly one
 * {@link Owner}; an independent hotel is simply an owner with a single property.
 *
 * <p>The property is the catalogue view (what is sold and at what base price). How many rooms are free
 * on a given night lives in {@code RoomInventory}, which changes far more often.
 */
public record Property(
        PropertyId id,
        OwnerId ownerId,
        String name,
        Location location,
        StarRating starRating,
        Set<Amenity> amenities,
        List<RoomType> roomTypes) {

    /** Keeps one listing, and its part of every search result, to a bounded size. */
    public static final int MAX_ROOM_TYPES = 50;

    public Property {
        Guard.notNull(id, "property id");
        Guard.notNull(ownerId, "owner id");
        name = Guard.notBlank(name, "property name");
        Guard.notNull(location, "location");
        Guard.notNull(starRating, "starRating");
        Guard.require(amenities == null || amenities.stream().noneMatch(Objects::isNull), "amenities must not contain null");
        amenities = amenities == null ? Set.of() : Set.copyOf(amenities);
        Guard.require(roomTypes != null && !roomTypes.isEmpty(), "a property needs at least one room type");
        Guard.require(roomTypes.size() <= MAX_ROOM_TYPES, "a property can have at most " + MAX_ROOM_TYPES + " room types");
        Guard.require(hasUniqueNames(roomTypes), "room type names must be unique within a property");
        roomTypes = List.copyOf(roomTypes);
    }

    public RoomType roomType(RoomTypeId roomTypeId) {
        return roomTypes.stream()
                .filter(roomType -> roomType.id().equals(roomTypeId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Room type", roomTypeId + " in property " + id));
    }

    public boolean hasAllAmenities(Set<Amenity> requiredAmenities) {
        return amenities.containsAll(requiredAmenities);
    }

    private static boolean hasUniqueNames(List<RoomType> roomTypes) {
        long distinctNames = roomTypes.stream()
                .map(roomType -> roomType.name().toLowerCase(Locale.ROOT))
                .distinct()
                .count();
        return distinctNames == roomTypes.size();
    }
}
