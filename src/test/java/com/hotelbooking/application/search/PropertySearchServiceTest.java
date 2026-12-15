package com.hotelbooking.application.search;

import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.common.StayDates;
import com.hotelbooking.domain.common.ValidationException;
import com.hotelbooking.domain.property.Amenity;
import com.hotelbooking.domain.property.Property;
import com.hotelbooking.domain.search.AmenitiesFilter;
import com.hotelbooking.domain.search.LocalityFilter;
import com.hotelbooking.domain.search.MinimumStarRatingFilter;
import com.hotelbooking.domain.search.PriceRangeFilter;
import com.hotelbooking.domain.search.PropertyMatch;
import com.hotelbooking.domain.search.RoomOffer;
import com.hotelbooking.domain.search.SearchCriteria;
import com.hotelbooking.domain.search.SearchFilter;
import com.hotelbooking.support.TestBookingSystem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.hotelbooking.support.TestBookingSystem.roomType;
import static com.hotelbooking.support.TestBookingSystem.stay;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PropertySearchServiceTest {

    private static final StayDates STAY = stay(6, 2);

    private final TestBookingSystem system = new TestBookingSystem();
    private Property homestay;

    @BeforeEach
    void onboardProperties() {
        homestay = system.onboardSingleRoomHomestay();
        system.onboard("Coastline Residency", "Bengaluru", "Indiranagar", 4, Set.of(Amenity.WIFI, Amenity.POOL),
                roomType("Deluxe King", 2, 10, 4500), roomType("Family Suite", 4, 3, 8000));
        system.onboard("Coastline Beach Resort", "Goa", "Calangute", 5, Set.of(Amenity.POOL),
                roomType("Sea View", 2, 8, 7500));
    }

    @Test
    void findsPropertiesInTheCityCheapestFirst() {
        assertThat(propertyNames(search("bengaluru", STAY, 2)))
                .containsExactly("Green Leaf Homestay", "Coastline Residency");
    }

    @Test
    void leavesOutAPropertyWhoseOnlyRoomIsTakenOnAnyNightOfTheStay() {
        system.book(homestay, stay(7, 2));

        assertThat(propertyNames(search("Bengaluru", STAY, 2))).containsExactly("Coastline Residency");
        assertThat(propertyNames(search("Bengaluru", stay(9, 1), 2))).contains("Green Leaf Homestay");
    }

    @Test
    void offersOnlyRoomTypesBigEnoughForTheGuests() {
        List<PropertyMatch> matches = search("Bengaluru", STAY, 3);

        assertThat(matches).singleElement().satisfies(match ->
                assertThat(match.offers()).extracting(offer -> offer.roomType().name()).containsExactly("Family Suite"));
    }

    @Test
    void pricesEachOfferForTheWholeStay() {
        RoomOffer deluxe = offersAt("Coastline Residency", search("Bengaluru", STAY, 2)).getFirst();

        assertThat(deluxe.totalPrice()).isEqualTo(Money.of(9000));
        assertThat(deluxe.averageNightlyPrice()).isEqualTo(Money.of(4500));
        assertThat(deluxe.availableRooms()).isEqualTo(10);
    }

    @Test
    void priceRangeFilterKeepsOnlyOffersWithinTheNightlyRange() {
        var matches = search("Bengaluru", STAY, 2, new PriceRangeFilter(Money.of(3000), Money.of(5000)));

        assertThat(propertyNames(matches)).containsExactly("Coastline Residency");
        assertThat(offersAt("Coastline Residency", matches)).extracting(offer -> offer.roomType().name())
                .containsExactly("Deluxe King");
    }

    @Test
    void priceRangeBoundsAreInclusive() {
        var matches = search("Bengaluru", STAY, 2, new PriceRangeFilter(Money.of(4500), Money.of(4500)));

        assertThat(offersAt("Coastline Residency", matches)).extracting(offer -> offer.roomType().name())
                .containsExactly("Deluxe King");
    }

    @Test
    void aPriceRangeMayBeOpenOnEitherSide() {
        assertThat(propertyNames(search("Bengaluru", STAY, 2, new PriceRangeFilter(null, Money.of(3000)))))
                .containsExactly("Green Leaf Homestay");

        var fromFiveThousand = search("Bengaluru", STAY, 2, new PriceRangeFilter(Money.of(5000), null));

        assertThat(propertyNames(fromFiveThousand)).containsExactly("Coastline Residency");
        assertThat(offersAt("Coastline Residency", fromFiveThousand)).extracting(offer -> offer.roomType().name())
                .containsExactly("Family Suite");
    }

    @Test
    void aPriceRangeNeedsABoundAndAMinimumNotAboveItsMaximum() {
        assertThatThrownBy(() -> new PriceRangeFilter(null, null))
                .isInstanceOf(ValidationException.class)
                .hasMessage("a price range needs a minimum or a maximum");
        assertThatThrownBy(() -> new PriceRangeFilter(Money.of(5000), Money.of(3000)))
                .isInstanceOf(ValidationException.class)
                .hasMessage("minimum price must not be above maximum price");
    }

    @Test
    void amenitiesFilterRequiresEveryRequestedAmenity() {
        var matches = search("Bengaluru", STAY, 2, new AmenitiesFilter(Set.of(Amenity.WIFI, Amenity.POOL)));

        assertThat(propertyNames(matches)).containsExactly("Coastline Residency");
    }

    @Test
    void starRatingFilterKeepsPropertiesAtOrAboveTheMinimum() {
        assertThat(propertyNames(search("Bengaluru", STAY, 2, new MinimumStarRatingFilter(4))))
                .containsExactly("Coastline Residency");
    }

    @Test
    void localityFilterNarrowsTheCity() {
        assertThat(propertyNames(search("Bengaluru", STAY, 2, new LocalityFilter("koramangala"))))
                .containsExactly("Green Leaf Homestay");
    }

    @Test
    void aLocalityAloneFindsItsPropertiesWhateverTheCity() {
        assertThat(propertyNames(search(null, STAY, 2, new LocalityFilter("Calangute"))))
                .containsExactly("Coastline Beach Resort");
    }

    @Test
    void withoutACityEveryAvailablePropertyIsListedCheapestFirst() {
        assertThat(propertyNames(search(null, STAY, 2)))
                .containsExactly("Green Leaf Homestay", "Coastline Residency", "Coastline Beach Resort");
    }

    @Test
    void aNewFilterPlugsInWithoutChangingTheSearch() {
        SearchFilter petFriendlyOnly = (property, offer) -> property.amenities().contains(Amenity.PET_FRIENDLY);

        assertThat(search("Bengaluru", STAY, 2, petFriendlyOnly)).isEmpty();
    }

    @Test
    void rejectsAStayThatHasAlreadyStarted() {
        assertThatThrownBy(() -> search("Bengaluru", stay(-1, 2), 2))
                .isInstanceOf(ValidationException.class);
    }

    private List<PropertyMatch> search(String city, StayDates stay, int guests, SearchFilter... filters) {
        return system.searchService.search(new SearchCriteria(city, stay, guests, List.of(filters)));
    }

    private static List<String> propertyNames(List<PropertyMatch> matches) {
        return matches.stream().map(match -> match.property().name()).toList();
    }

    private static List<RoomOffer> offersAt(String propertyName, List<PropertyMatch> matches) {
        return matches.stream()
                .filter(match -> match.property().name().equals(propertyName))
                .findFirst()
                .orElseThrow()
                .offers();
    }
}
