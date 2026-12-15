package com.hotelbooking.domain.common;

/**
 * The request is well formed but the current state of the system does not allow it,
 * e.g. the room is sold out or the booking is already cancelled.
 */
public non-sealed class BusinessRuleViolationException extends DomainException {

    public BusinessRuleViolationException(String errorCode, String message) {
        super(errorCode, message);
    }
}
