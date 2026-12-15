package com.hotelbooking.domain.search;

import com.hotelbooking.domain.common.Guard;
import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.property.Property;

/**
 * Keeps offers whose average nightly price is within the range, which is how guests think about price.
 * Either bound may be null, meaning unbounded on that side.
 */
public record PriceRangeFilter(Money minNightlyPrice, Money maxNightlyPrice) implements SearchFilter {

    public PriceRangeFilter {
        Guard.require(minNightlyPrice != null || maxNightlyPrice != null, "a price range needs a minimum or a maximum");
        Guard.require(minNightlyPrice == null || maxNightlyPrice == null || !minNightlyPrice.isGreaterThan(maxNightlyPrice),
                "minimum price must not be above maximum price");
    }

    @Override
    public boolean matches(Property property, RoomOffer offer) {
        Money nightlyPrice = offer.averageNightlyPrice();
        boolean aboveMinimum = minNightlyPrice == null || !nightlyPrice.isLessThan(minNightlyPrice);
        boolean belowMaximum = maxNightlyPrice == null || !nightlyPrice.isGreaterThan(maxNightlyPrice);
        return aboveMinimum && belowMaximum;
    }
}
