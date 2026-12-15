package com.hotelbooking.application.search;

import com.hotelbooking.application.booking.BookingProperties;
import com.hotelbooking.application.inventory.InventoryService;
import com.hotelbooking.domain.common.StayDates;
import com.hotelbooking.domain.pricing.PricingStrategy;
import com.hotelbooking.domain.property.Property;
import com.hotelbooking.domain.property.PropertyRepository;
import com.hotelbooking.domain.property.RoomType;
import com.hotelbooking.domain.search.PropertyMatch;
import com.hotelbooking.domain.search.RoomOffer;
import com.hotelbooking.domain.search.SearchCriteria;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Finds properties (in one city, or in all of them) with a room that fits the guests and is free for every
 * night of the stay, then applies the optional filters. Results are sorted by their cheapest offer.
 */
@Service
public class PropertySearchService {

    private final PropertyRepository propertyRepository;
    private final InventoryService inventoryService;
    private final PricingStrategy pricingStrategy;
    private final BookingProperties bookingProperties;
    private final Clock clock;

    public PropertySearchService(PropertyRepository propertyRepository, InventoryService inventoryService,
                                 PricingStrategy pricingStrategy, BookingProperties bookingProperties, Clock clock) {
        this.propertyRepository = propertyRepository;
        this.inventoryService = inventoryService;
        this.pricingStrategy = pricingStrategy;
        this.bookingProperties = bookingProperties;
        this.clock = clock;
    }

    public List<PropertyMatch> search(SearchCriteria criteria) {
        criteria.stay().ensureBookableOn(LocalDate.now(clock), bookingProperties.maxStayNights(),
                bookingProperties.maxDaysAhead());
        List<Property> candidates = criteria.city() == null
                ? propertyRepository.findAll()
                : propertyRepository.findByCity(criteria.city());
        return candidates.stream()
                .flatMap(property -> match(property, criteria).stream())
                .sorted(Comparator.comparing(PropertyMatch::cheapestTotalPrice)
                        .thenComparing(match -> match.property().name())
                        .thenComparing(match -> match.property().id().value())) // a stable order for equal prices
                .toList();
    }

    private Optional<PropertyMatch> match(Property property, SearchCriteria criteria) {
        List<RoomOffer> offers = property.roomTypes().stream()
                .filter(roomType -> roomType.canHost(criteria.guests()))
                .flatMap(roomType -> offerFor(roomType, criteria.stay()).stream())
                .filter(offer -> criteria.filters().stream().allMatch(filter -> filter.matches(property, offer)))
                .toList();
        return offers.isEmpty() ? Optional.empty() : Optional.of(new PropertyMatch(property, offers));
    }

    private Optional<RoomOffer> offerFor(RoomType roomType, StayDates stay) {
        int availableRooms = inventoryService.availableRooms(roomType.id(), stay);
        if (availableRooms <= 0) {
            return Optional.empty();
        }
        return Optional.of(RoomOffer.of(roomType, availableRooms, pricingStrategy.priceFor(roomType, stay), stay));
    }
}
