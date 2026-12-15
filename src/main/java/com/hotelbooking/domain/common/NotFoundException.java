package com.hotelbooking.domain.common;

public final class NotFoundException extends DomainException {

    public NotFoundException(String resourceName, Object id) {
        super("NOT_FOUND", resourceName + " " + id + " was not found");
    }
}
