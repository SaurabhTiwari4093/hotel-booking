package com.hotelbooking.domain.property;

import com.hotelbooking.domain.common.NotFoundException;

import java.util.Optional;

public interface OwnerRepository {

    Owner save(Owner owner);

    Optional<Owner> findById(OwnerId ownerId);

    default Owner getById(OwnerId ownerId) {
        return findById(ownerId).orElseThrow(() -> new NotFoundException("Owner", ownerId));
    }
}
