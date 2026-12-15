package com.hotelbooking.domain.search;

import com.hotelbooking.domain.property.Amenity;
import com.hotelbooking.domain.property.Property;

import java.util.Set;

/** Keeps properties that have every requested amenity. */
public record AmenitiesFilter(Set<Amenity> requiredAmenities) implements SearchFilter {

    public AmenitiesFilter {
        requiredAmenities = Set.copyOf(requiredAmenities);
    }

    @Override
    public boolean matches(Property property, RoomOffer offer) {
        return property.hasAllAmenities(requiredAmenities);
    }
}
