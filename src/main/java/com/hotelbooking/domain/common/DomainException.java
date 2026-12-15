package com.hotelbooking.domain.common;

/**
 * Base type for every business failure. The error code is stable and safe to return to API clients.
 * Sealed so that the API layer can map each kind to an HTTP status exhaustively.
 */
public abstract sealed class DomainException extends RuntimeException
        permits ValidationException, NotFoundException, BusinessRuleViolationException {

    private final String errorCode;

    protected DomainException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public String errorCode() {
        return errorCode;
    }
}
