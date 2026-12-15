package com.hotelbooking.application.property;

import com.hotelbooking.domain.common.NotFoundException;
import com.hotelbooking.domain.common.ValidationException;
import com.hotelbooking.domain.property.Amenity;
import com.hotelbooking.domain.property.Location;
import com.hotelbooking.domain.property.OwnerId;
import com.hotelbooking.domain.property.Property;
import com.hotelbooking.support.TestBookingSystem;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.stream.IntStream;
import java.util.Set;

import static com.hotelbooking.support.TestBookingSystem.roomType;
import static com.hotelbooking.support.TestBookingSystem.stay;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PropertyServiceTest {

    private final TestBookingSystem system = new TestBookingSystem();
    private final PropertyService propertyService = system.propertyService;

    @Test
    void aChainAndAStandaloneHotelUseTheSameOnboardingPath() {
        OwnerId chainId = propertyService.registerOwner("Coastline Hotels").id();
        OwnerId independentId = propertyService.registerOwner("Green Leaf Stays").id();

        propertyService.addProperty(command(chainId, "Coastline Residency", "Bengaluru"));
        propertyService.addProperty(command(chainId, "Coastline Beach Resort", "Goa"));
        propertyService.addProperty(command(independentId, "Green Leaf Homestay", "Bengaluru"));

        assertThat(propertyService.propertiesOf(chainId)).extracting(Property::name)
                .containsExactlyInAnyOrder("Coastline Residency", "Coastline Beach Resort");
        assertThat(propertyService.propertiesOf(independentId)).extracting(Property::name)
                .containsExactly("Green Leaf Homestay");
    }

    @Test
    void everyRoomTypeOfANewPropertyIsBookableAtOnce() {
        OwnerId ownerId = propertyService.registerOwner("Coastline Hotels").id();

        Property property = propertyService.addProperty(command(ownerId, "Coastline Residency", "Bengaluru"));

        assertThat(property.roomTypes()).allSatisfy(roomType ->
                assertThat(system.inventoryService.availableRooms(roomType.id(), stay(1, 1)))
                        .isEqualTo(roomType.totalRooms()));
    }

    @Test
    void aPropertyNeedsAnExistingOwner() {
        assertThatThrownBy(() -> propertyService.addProperty(command(OwnerId.newId(), "Orphan Inn", "Pune")))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void roomTypeNamesMustBeUniqueWithinAProperty() {
        OwnerId ownerId = propertyService.registerOwner("Coastline Hotels").id();
        var duplicateNames = new AddPropertyCommand(ownerId, "Coastline Residency",
                new Location("Bengaluru", "Indiranagar", null), 4, Set.of(),
                List.of(roomType("Deluxe", 2, 5, 4000), roomType("deluxe", 3, 2, 6000)));

        assertThatThrownBy(() -> propertyService.addProperty(duplicateNames))
                .isInstanceOf(ValidationException.class)
                .hasMessage("room type names must be unique within a property");
    }

    @Test
    void aNightlyRateAboveTheCapIsRejected() {
        OwnerId ownerId = propertyService.registerOwner("Coastline Hotels").id();
        var absurdRate = new AddPropertyCommand(ownerId, "Coastline Residency",
                new Location("Bengaluru", "Indiranagar", null), 4, Set.of(),
                List.of(roomType("Deluxe", 2, 5, 10_000_001)));

        assertThatThrownBy(() -> propertyService.addProperty(absurdRate))
                .isInstanceOf(ValidationException.class)
                .hasMessage("nightlyRate cannot exceed 10000000.00");
    }

    @Test
    void aNightlyRateOfZeroIsRejected() {
        OwnerId ownerId = propertyService.registerOwner("Coastline Hotels").id();
        var freeRoom = new AddPropertyCommand(ownerId, "Coastline Residency",
                new Location("Bengaluru", "Indiranagar", null), 4, Set.of(),
                List.of(roomType("Deluxe", 2, 5, 0)));

        assertThatThrownBy(() -> propertyService.addProperty(freeRoom))
                .isInstanceOf(ValidationException.class)
                .hasMessage("nightlyRate must be greater than zero");
    }

    @Test
    void aPropertyNeedsAtLeastOneRoomType() {
        OwnerId ownerId = propertyService.registerOwner("Coastline Hotels").id();
        var noRooms = new AddPropertyCommand(ownerId, "Coastline Residency",
                new Location("Bengaluru", "Indiranagar", null), 4, Set.of(), List.of());

        assertThatThrownBy(() -> propertyService.addProperty(noRooms))
                .isInstanceOf(ValidationException.class)
                .hasMessage("a property needs at least one room type");
    }

    private static AddPropertyCommand command(OwnerId ownerId, String propertyName, String city) {
        return new AddPropertyCommand(ownerId, propertyName, new Location(city, "Centre", null), 4,
                Set.of(Amenity.WIFI), List.of(roomType("Deluxe", 2, 5, 4000), roomType("Suite", 4, 2, 8000)));
    }

    @Test
    void aPropertyHasAtMostFiftyRoomTypes() {
        OwnerId ownerId = propertyService.registerOwner("Coastline Hotels").id();

        assertThat(propertyService.addProperty(withRoomTypes(ownerId, 50)).roomTypes()).hasSize(50);
        assertThatThrownBy(() -> propertyService.addProperty(withRoomTypes(ownerId, 51)))
                .isInstanceOf(ValidationException.class)
                .hasMessage("a property can have at most 50 room types");
    }

    @Test
    void amenitiesMustNotContainNull() {
        OwnerId ownerId = propertyService.registerOwner("Coastline Hotels").id();
        Set<Amenity> withNull = new HashSet<>(Arrays.asList(Amenity.WIFI, null));
        var command = new AddPropertyCommand(ownerId, "Coastline Residency",
                new Location("Bengaluru", "Indiranagar", null), 4, withNull, List.of(roomType("Deluxe", 2, 5, 4000)));

        assertThatThrownBy(() -> propertyService.addProperty(command))
                .isInstanceOf(ValidationException.class)
                .hasMessage("amenities must not contain null");
    }

    private static AddPropertyCommand withRoomTypes(OwnerId ownerId, int count) {
        return new AddPropertyCommand(ownerId, "Coastline Residency " + count,
                new Location("Bengaluru", "Indiranagar", null), 4, Set.of(),
                IntStream.rangeClosed(1, count).mapToObj(number -> roomType("Room " + number, 2, 1, 2000)).toList());
    }
}
