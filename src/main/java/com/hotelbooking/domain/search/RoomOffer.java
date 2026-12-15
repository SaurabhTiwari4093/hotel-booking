package com.hotelbooking.domain.search;

import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.common.StayDates;
import com.hotelbooking.domain.property.RoomType;

/** A room type that is free for the whole stay, priced for that stay. */
public record RoomOffer(RoomType roomType, int availableRooms, Money totalPrice, Money averageNightlyPrice) {

    public static RoomOffer of(RoomType roomType, int availableRooms, Money totalPrice, StayDates stay) {
        return new RoomOffer(roomType, availableRooms, totalPrice, totalPrice.dividedBy(stay.numberOfNights()));
    }
}
