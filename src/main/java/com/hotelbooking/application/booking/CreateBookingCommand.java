package com.hotelbooking.application.booking;

import com.hotelbooking.domain.common.StayDates;
import com.hotelbooking.domain.property.PropertyId;
import com.hotelbooking.domain.property.RoomTypeId;

public record CreateBookingCommand(
        PropertyId propertyId,
        RoomTypeId roomTypeId,
        String guestName,
        int guests,
        StayDates stay) {
}
