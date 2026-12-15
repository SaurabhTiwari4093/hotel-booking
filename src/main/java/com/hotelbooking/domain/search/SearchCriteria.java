package com.hotelbooking.domain.search;

import com.hotelbooking.domain.common.Guard;
import com.hotelbooking.domain.common.StayDates;

import java.util.List;

/**
 * The required part of a search (when, how many), an optional city, and any optional filters such as locality.
 * Without a city the search covers every city, which is how guests browse.
 *
 * @param city the city to search in, or null for every city
 */
public record SearchCriteria(String city, StayDates stay, int guests, List<SearchFilter> filters) {

    public SearchCriteria {
        city = city == null || city.isBlank() ? null : Guard.plainText(city, "city");
        Guard.notNull(stay, "stay");
        Guard.positive(guests, "guests");
        filters = filters == null ? List.of() : List.copyOf(filters);
    }
}
