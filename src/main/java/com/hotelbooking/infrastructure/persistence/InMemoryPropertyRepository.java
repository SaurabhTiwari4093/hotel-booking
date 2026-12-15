package com.hotelbooking.infrastructure.persistence;

import com.hotelbooking.domain.property.OwnerId;
import com.hotelbooking.domain.property.Property;
import com.hotelbooking.domain.property.PropertyId;
import com.hotelbooking.domain.property.PropertyRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class InMemoryPropertyRepository extends InMemoryRepository<PropertyId, Property> implements PropertyRepository {

    public InMemoryPropertyRepository() {
        super(Property::id);
    }

    @Override
    public List<Property> findByOwnerId(OwnerId ownerId) {
        return all().filter(property -> property.ownerId().equals(ownerId)).toList();
    }

    @Override
    public List<Property> findByCity(String city) {
        return all().filter(property -> property.location().isInCity(city)).toList();
    }

    @Override
    public List<Property> findAll() {
        return all().toList();
    }
}
