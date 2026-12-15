package com.hotelbooking.infrastructure.persistence;

import com.hotelbooking.domain.property.Owner;
import com.hotelbooking.domain.property.OwnerId;
import com.hotelbooking.domain.property.OwnerRepository;
import org.springframework.stereotype.Repository;

@Repository
public class InMemoryOwnerRepository extends InMemoryRepository<OwnerId, Owner> implements OwnerRepository {

    public InMemoryOwnerRepository() {
        super(Owner::id);
    }
}
