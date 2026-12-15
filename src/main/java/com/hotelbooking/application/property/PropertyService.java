package com.hotelbooking.application.property;

import com.hotelbooking.application.inventory.InventoryService;
import com.hotelbooking.domain.property.Owner;
import com.hotelbooking.domain.property.OwnerId;
import com.hotelbooking.domain.property.OwnerRepository;
import com.hotelbooking.domain.property.Property;
import com.hotelbooking.domain.property.PropertyId;
import com.hotelbooking.domain.property.PropertyRepository;
import com.hotelbooking.domain.property.StarRating;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Onboarding: owners register once, then add properties to their account. A standalone hotel and a chain
 * use exactly the same calls; the chain simply adds more than one property.
 */
@Service
public class PropertyService {

    private static final Logger log = LoggerFactory.getLogger(PropertyService.class);

    private final OwnerRepository ownerRepository;
    private final PropertyRepository propertyRepository;
    private final InventoryService inventoryService;

    public PropertyService(OwnerRepository ownerRepository, PropertyRepository propertyRepository,
                           InventoryService inventoryService) {
        this.ownerRepository = ownerRepository;
        this.propertyRepository = propertyRepository;
        this.inventoryService = inventoryService;
    }

    public Owner registerOwner(String ownerName) {
        Owner owner = ownerRepository.save(new Owner(OwnerId.newId(), ownerName));
        log.info("Registered owner {} ({})", owner.id(), owner.name());
        return owner;
    }

    public Owner getOwner(OwnerId ownerId) {
        return ownerRepository.getById(ownerId);
    }

    public Property addProperty(AddPropertyCommand command) {
        ownerRepository.getById(command.ownerId());
        Property property = new Property(
                PropertyId.newId(),
                command.ownerId(),
                command.name(),
                command.location(),
                new StarRating(command.starRating()),
                command.amenities(),
                command.roomTypes().stream().map(AddPropertyCommand.NewRoomType::toRoomType).toList());
        // Inventory first: once saved, the property shows up in search, which reads its room counts.
        property.roomTypes().forEach(inventoryService::startTracking);
        propertyRepository.save(property);
        log.info("Owner {} added property {} ({}) with {} room types",
                property.ownerId(), property.id(), property.name(), property.roomTypes().size());
        return property;
    }

    public Property getProperty(PropertyId propertyId) {
        return propertyRepository.getById(propertyId);
    }

    public List<Property> propertiesOf(OwnerId ownerId) {
        ownerRepository.getById(ownerId);
        return propertyRepository.findByOwnerId(ownerId);
    }
}
