package com.hotelbooking.domain.property;

import com.hotelbooking.domain.common.NotFoundException;

import java.util.List;
import java.util.Optional;

public interface PropertyRepository {

    Property save(Property property);

    Optional<Property> findById(PropertyId propertyId);

    List<Property> findByOwnerId(OwnerId ownerId);

    List<Property> findByCity(String city);

    List<Property> findAll();

    default Property getById(PropertyId propertyId) {
        return findById(propertyId).orElseThrow(() -> new NotFoundException("Property", propertyId));
    }
}
