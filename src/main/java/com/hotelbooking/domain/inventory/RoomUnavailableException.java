package com.hotelbooking.domain.inventory;

import com.hotelbooking.domain.common.BusinessRuleViolationException;
import com.hotelbooking.domain.common.StayDates;
import com.hotelbooking.domain.property.RoomTypeId;

public class RoomUnavailableException extends BusinessRuleViolationException {

    public RoomUnavailableException(RoomTypeId roomTypeId, StayDates stay) {
        super("ROOM_UNAVAILABLE", "Room type " + roomTypeId + " has no free room for every night of " + stay);
    }
}
