package com.hotelbooking.api.owner;

import com.hotelbooking.domain.property.Owner;

public record OwnerResponse(String id, String name) {

    static OwnerResponse from(Owner owner) {
        return new OwnerResponse(owner.id().value(), owner.name());
    }
}
