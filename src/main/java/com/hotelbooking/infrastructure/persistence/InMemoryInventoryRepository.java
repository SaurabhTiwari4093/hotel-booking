package com.hotelbooking.infrastructure.persistence;

import com.hotelbooking.domain.inventory.InventoryRepository;
import com.hotelbooking.domain.inventory.RoomInventory;
import com.hotelbooking.domain.property.RoomTypeId;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class InMemoryInventoryRepository extends InMemoryRepository<RoomTypeId, RoomInventory>
        implements InventoryRepository {

    public InMemoryInventoryRepository() {
        super(RoomInventory::roomTypeId);
    }

    @Override
    public Optional<RoomInventory> findByRoomTypeId(RoomTypeId roomTypeId) {
        return findById(roomTypeId);
    }
}
