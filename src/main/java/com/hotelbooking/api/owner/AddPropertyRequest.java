package com.hotelbooking.api.owner;

import com.hotelbooking.application.property.AddPropertyCommand;
import com.hotelbooking.application.property.AddPropertyCommand.NewRoomType;
import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.property.Amenity;
import com.hotelbooking.domain.property.Location;
import com.hotelbooking.domain.property.OwnerId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

/** Only presence is checked here; ranges such as star rating 1 to 5 are enforced by the domain objects. */
public record AddPropertyRequest(
        @NotBlank String name,
        @NotNull @Valid LocationRequest location,
        @NotNull Integer starRating,
        Set<Amenity> amenities,
        @NotEmpty List<@NotNull @Valid RoomTypeRequest> roomTypes) {

    public record LocationRequest(@NotBlank String city, @NotBlank String locality, String addressLine) {
    }

    public record RoomTypeRequest(
            @NotBlank String name,
            @NotNull Integer capacity,
            @NotNull Integer totalRooms,
            @NotNull BigDecimal nightlyRate) {

        NewRoomType toNewRoomType() {
            return new NewRoomType(name, capacity, totalRooms, new Money(nightlyRate));
        }
    }

    AddPropertyCommand toCommand(OwnerId ownerId) {
        return new AddPropertyCommand(
                ownerId,
                name,
                new Location(location.city(), location.locality(), location.addressLine()),
                starRating,
                amenities,
                roomTypes.stream().map(RoomTypeRequest::toNewRoomType).toList());
    }
}
