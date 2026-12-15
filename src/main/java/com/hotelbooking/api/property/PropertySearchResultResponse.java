package com.hotelbooking.api.property;

import com.hotelbooking.domain.property.Amenity;
import com.hotelbooking.domain.property.Property;
import com.hotelbooking.domain.search.PropertyMatch;
import com.hotelbooking.domain.search.RoomOffer;

import java.math.BigDecimal;
import java.util.List;

public record PropertySearchResultResponse(
        String propertyId,
        String name,
        String city,
        String locality,
        int starRating,
        List<Amenity> amenities,
        List<RoomOfferResponse> availableRoomTypes) {

    public record RoomOfferResponse(
            String roomTypeId,
            String name,
            int capacity,
            int availableRooms,
            BigDecimal averageNightlyPrice,
            BigDecimal totalPrice) {

        static RoomOfferResponse from(RoomOffer offer) {
            return new RoomOfferResponse(offer.roomType().id().value(), offer.roomType().name(),
                    offer.roomType().capacity(), offer.availableRooms(), offer.averageNightlyPrice().amount(),
                    offer.totalPrice().amount());
        }
    }

    static PropertySearchResultResponse from(PropertyMatch match) {
        Property property = match.property();
        return new PropertySearchResultResponse(
                property.id().value(),
                property.name(),
                property.location().city(),
                property.location().locality(),
                property.starRating().stars(),
                property.amenities().stream().sorted().toList(),
                match.offers().stream().map(RoomOfferResponse::from).toList());
    }
}
