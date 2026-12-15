package com.hotelbooking.domain.inventory;

import com.hotelbooking.domain.common.Guard;
import com.hotelbooking.domain.common.StayDates;
import com.hotelbooking.domain.property.RoomType;
import com.hotelbooking.domain.property.RoomTypeId;

import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * How many rooms of one room type are reserved on each night. A stay is available only when every
 * one of its nights has a free room, which is what prevents double-booking for overlapping dates.
 *
 * <p>Writers must be serialised per room type by the caller ({@code InventoryService} does this with a
 * lock). The map is concurrent so that readers such as search never see a corrupted map; at worst they
 * see a reservation applied to some nights but not yet to others, and booking re-checks under the lock.
 */
public final class RoomInventory {

    private final RoomTypeId roomTypeId;
    private final int totalRooms;
    private final Map<LocalDate, Integer> reservedRoomsByNight = new ConcurrentHashMap<>();

    public RoomInventory(RoomTypeId roomTypeId, int totalRooms) {
        this.roomTypeId = Guard.notNull(roomTypeId, "room type id");
        this.totalRooms = Guard.positive(totalRooms, "totalRooms");
    }

    public static RoomInventory forRoomType(RoomType roomType) {
        return new RoomInventory(roomType.id(), roomType.totalRooms());
    }

    /** The number of rooms free on every night of the stay: the fullest night decides. */
    public int availableRooms(StayDates stay) {
        return stay.nights().mapToInt(this::availableRoomsOn).min().orElseThrow();
    }

    public boolean isAvailable(StayDates stay) {
        return availableRooms(stay) > 0;
    }

    public void reserve(StayDates stay) {
        if (!isAvailable(stay)) {
            throw new RoomUnavailableException(roomTypeId, stay);
        }
        stay.nights().forEach(night -> reservedRoomsByNight.merge(night, 1, Integer::sum));
    }

    public void release(StayDates stay) {
        boolean everyNightReserved = stay.nights().allMatch(night -> reservedRoomsOn(night) > 0);
        if (!everyNightReserved) {
            throw new IllegalStateException("Cannot release " + stay + " for room type " + roomTypeId
                    + ": not every night is reserved");
        }
        stay.nights().forEach(night ->
                reservedRoomsByNight.computeIfPresent(night, (date, reserved) -> reserved == 1 ? null : reserved - 1));
    }

    public RoomTypeId roomTypeId() {
        return roomTypeId;
    }

    private int availableRoomsOn(LocalDate night) {
        return totalRooms - reservedRoomsOn(night);
    }

    private int reservedRoomsOn(LocalDate night) {
        return reservedRoomsByNight.getOrDefault(night, 0);
    }
}
