package com.hotelbooking.domain.property;

import com.hotelbooking.domain.common.Guard;

public record StarRating(int stars) {

    public static final int MIN_STARS = 1;
    public static final int MAX_STARS = 5;

    public StarRating {
        Guard.require(stars >= MIN_STARS && stars <= MAX_STARS,
                "star rating must be between " + MIN_STARS + " and " + MAX_STARS);
    }

    public boolean isAtLeast(int minimumStars) {
        return stars >= minimumStars;
    }
}
