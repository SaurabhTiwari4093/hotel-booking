package com.hotelbooking.domain.search;

import com.hotelbooking.domain.property.Property;

/**
 * An optional search filter. Search builds a {@link RoomOffer} for every room type that can host the
 * guests and is free for the stay, then keeps the offers every filter accepts. Property-level filters
 * (amenities, star rating) look at the property; room-level filters (price) look at the offer.
 * A new filter is a new implementation; the search itself does not change.
 */
@FunctionalInterface
public interface SearchFilter {

    boolean matches(Property property, RoomOffer offer);
}
