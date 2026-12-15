package com.hotelbooking.domain.property;

import com.hotelbooking.domain.common.Guard;

/**
 * The account that onboards and manages properties: a single independent hotel or a chain with many.
 * Both are the same shape, an owner with one or more properties, so there is no separate code path
 * for standalone properties.
 */
public record Owner(OwnerId id, String name) {

    public Owner {
        Guard.notNull(id, "owner id");
        name = Guard.notBlank(name, "owner name");
    }
}
