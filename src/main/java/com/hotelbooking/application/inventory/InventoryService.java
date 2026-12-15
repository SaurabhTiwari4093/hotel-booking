package com.hotelbooking.application.inventory;

import com.hotelbooking.application.port.LockManager;
import com.hotelbooking.domain.common.StayDates;
import com.hotelbooking.domain.inventory.InventoryRepository;
import com.hotelbooking.domain.inventory.RoomInventory;
import com.hotelbooking.domain.property.RoomType;
import com.hotelbooking.domain.property.RoomTypeId;
import org.springframework.stereotype.Service;

import java.util.function.Consumer;

/**
 * The only way to change room inventory. Each change loads, checks, updates and saves the inventory of
 * one room type under that room type's lock, so two guests can never both take its last room.
 */
@Service
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final LockManager lockManager;

    public InventoryService(InventoryRepository inventoryRepository, LockManager lockManager) {
        this.inventoryRepository = inventoryRepository;
        this.lockManager = lockManager;
    }

    public void startTracking(RoomType roomType) {
        inventoryRepository.save(RoomInventory.forRoomType(roomType));
    }

    /** A lock-free read for search; booking re-checks availability under the lock in {@link #reserve}. */
    public int availableRooms(RoomTypeId roomTypeId, StayDates stay) {
        return inventoryRepository.getByRoomTypeId(roomTypeId).availableRooms(stay);
    }

    public void reserve(RoomTypeId roomTypeId, StayDates stay) {
        updateInventory(roomTypeId, inventory -> inventory.reserve(stay));
    }

    public void release(RoomTypeId roomTypeId, StayDates stay) {
        updateInventory(roomTypeId, inventory -> inventory.release(stay));
    }

    private void updateInventory(RoomTypeId roomTypeId, Consumer<RoomInventory> change) {
        lockManager.withLock(roomTypeId, () -> {
            RoomInventory inventory = inventoryRepository.getByRoomTypeId(roomTypeId);
            change.accept(inventory);
            inventoryRepository.save(inventory);
        });
    }
}
