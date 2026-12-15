package com.hotelbooking.domain.search;

import com.hotelbooking.domain.common.Guard;
import com.hotelbooking.domain.property.Property;

/** Narrows a city search to one locality, e.g. Indiranagar in Bengaluru. */
public record LocalityFilter(String locality) implements SearchFilter {

    public LocalityFilter {
        locality = Guard.notBlank(locality, "locality");
    }

    @Override
    public boolean matches(Property property, RoomOffer offer) {
        return property.location().isInLocality(locality);
    }
}
