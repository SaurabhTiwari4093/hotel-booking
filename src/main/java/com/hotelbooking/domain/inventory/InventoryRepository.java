package com.hotelbooking.domain.inventory;

import com.hotelbooking.domain.common.NotFoundException;
import com.hotelbooking.domain.property.RoomTypeId;

import java.util.Optional;

public interface InventoryRepository {

    RoomInventory save(RoomInventory inventory);

    Optional<RoomInventory> findByRoomTypeId(RoomTypeId roomTypeId);

    default RoomInventory getByRoomTypeId(RoomTypeId roomTypeId) {
        return findByRoomTypeId(roomTypeId).orElseThrow(() -> new NotFoundException("Inventory for room type", roomTypeId));
    }
}
