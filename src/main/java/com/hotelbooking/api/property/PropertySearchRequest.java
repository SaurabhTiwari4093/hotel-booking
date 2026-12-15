package com.hotelbooking.api.property;

import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.common.StayDates;
import com.hotelbooking.domain.property.Amenity;
import com.hotelbooking.domain.search.AmenitiesFilter;
import com.hotelbooking.domain.search.LocalityFilter;
import com.hotelbooking.domain.search.MinimumStarRatingFilter;
import com.hotelbooking.domain.search.PriceRangeFilter;
import com.hotelbooking.domain.search.SearchCriteria;
import com.hotelbooking.domain.search.SearchFilter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Search query parameters. checkIn, checkOut and guests are required. city and locality are optional, alone or
 * together; with neither, every available property is listed. Every other parameter is an optional filter.
 */
public record PropertySearchRequest(
        @Schema(description = "Leave out to search every city") String city,
        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkIn,
        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkOut,
        @NotNull Integer guests,
        @Schema(description = "Narrows to one locality, within the city if one is given") String locality,
        @Schema(description = "Lowest average nightly price, in INR") BigDecimal minPrice,
        @Schema(description = "Highest average nightly price, in INR") BigDecimal maxPrice,
        @Schema(description = "The property must have all of these") Set<Amenity> amenities,
        Integer minStarRating) {

    SearchCriteria toCriteria() {
        return new SearchCriteria(city, new StayDates(checkIn, checkOut), guests, filters());
    }

    /**
     * Each optional filter parameter (or the minPrice/maxPrice pair) becomes one {@link SearchFilter}. A new
     * filter needs a new parameter and one {@code if} here; the search service does not change.
     */
    private List<SearchFilter> filters() {
        List<SearchFilter> filters = new ArrayList<>();
        if (locality != null && !locality.isBlank()) {
            filters.add(new LocalityFilter(locality));
        }
        if (minPrice != null || maxPrice != null) {
            filters.add(new PriceRangeFilter(toMoney(minPrice), toMoney(maxPrice)));
        }
        // A trailing comma (amenities=WIFI,) binds an empty entry as null, so empty entries are dropped.
        Set<Amenity> requestedAmenities = amenities == null ? Set.of() : amenities.stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toUnmodifiableSet());
        if (!requestedAmenities.isEmpty()) {
            filters.add(new AmenitiesFilter(requestedAmenities));
        }
        if (minStarRating != null) {
            filters.add(new MinimumStarRatingFilter(minStarRating));
        }
        return filters;
    }

    private static Money toMoney(BigDecimal amount) {
        return amount == null ? null : new Money(amount);
    }
}
