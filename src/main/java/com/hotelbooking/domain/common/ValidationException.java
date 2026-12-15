package com.hotelbooking.domain.common;

/** The input breaks an invariant of the domain, e.g. a check-out date before the check-in date. */
public final class ValidationException extends DomainException {

    public static final String ERROR_CODE = "VALIDATION_FAILED";

    public ValidationException(String message) {
        super(ERROR_CODE, message);
    }
}
