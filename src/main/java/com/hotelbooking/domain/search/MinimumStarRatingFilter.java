package com.hotelbooking.domain.search;

import com.hotelbooking.domain.common.Guard;
import com.hotelbooking.domain.property.Property;
import com.hotelbooking.domain.property.StarRating;

public record MinimumStarRatingFilter(int minimumStars) implements SearchFilter {

    public MinimumStarRatingFilter {
        Guard.require(minimumStars >= StarRating.MIN_STARS && minimumStars <= StarRating.MAX_STARS,
                "minimum star rating must be between " + StarRating.MIN_STARS + " and " + StarRating.MAX_STARS);
    }

    @Override
    public boolean matches(Property property, RoomOffer offer) {
        return property.starRating().isAtLeast(minimumStars);
    }
}
