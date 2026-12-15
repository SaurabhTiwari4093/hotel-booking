package com.hotelbooking.domain.search;

import com.hotelbooking.domain.common.Guard;
import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.property.Property;

import java.util.Comparator;
import java.util.List;

/** A property that has at least one room offer matching the search. */
public record PropertyMatch(Property property, List<RoomOffer> offers) {

    public PropertyMatch {
        Guard.require(offers != null && !offers.isEmpty(), "a property match needs at least one offer");
        offers = offers.stream().sorted(Comparator.comparing(RoomOffer::totalPrice)).toList();
    }

    public Money cheapestTotalPrice() {
        return offers.getFirst().totalPrice();
    }
}
