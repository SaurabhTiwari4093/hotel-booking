package com.hotelbooking.api.booking;

import com.hotelbooking.application.booking.CreateBookingCommand;
import com.hotelbooking.domain.common.StayDates;
import com.hotelbooking.domain.property.PropertyId;
import com.hotelbooking.domain.property.RoomTypeId;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record CreateBookingRequest(
        @NotBlank String propertyId,
        @NotBlank String roomTypeId,
        @NotBlank String guestName,
        @NotNull Integer guests,
        @NotNull LocalDate checkIn,
        @NotNull LocalDate checkOut) {

    CreateBookingCommand toCommand() {
        return new CreateBookingCommand(new PropertyId(propertyId), new RoomTypeId(roomTypeId), guestName, guests,
                new StayDates(checkIn, checkOut));
    }
}
