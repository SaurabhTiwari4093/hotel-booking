package com.hotelbooking.api.error;

import com.hotelbooking.application.port.PaymentGatewayException;
import com.hotelbooking.domain.common.BusinessRuleViolationException;
import com.hotelbooking.domain.common.DomainException;
import com.hotelbooking.domain.common.NotFoundException;
import com.hotelbooking.domain.common.ValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.stream.Collectors;

/**
 * Turns failures into RFC 9457 problem responses (the successor to RFC 7807) with a stable {@code errorCode}.
 * Spring's own request errors (unreadable JSON, missing header) are handled by the parent class in the same
 * format.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private static final String ERROR_CODE = "errorCode";
    private static final String INTERNAL_ERROR = "INTERNAL_ERROR";

    @ExceptionHandler(DomainException.class)
    public ProblemDetail handleDomainException(DomainException exception) {
        HttpStatus status = switch (exception) {
            case ValidationException invalidInput -> HttpStatus.BAD_REQUEST;
            case NotFoundException missingResource -> HttpStatus.NOT_FOUND;
            case BusinessRuleViolationException ruleViolation -> HttpStatus.CONFLICT;
        };
        return problem(status, exception.errorCode(), exception.getMessage());
    }

    @ExceptionHandler(PaymentGatewayException.class)
    public ProblemDetail handlePaymentGatewayException(PaymentGatewayException exception) {
        log.warn("Payment gateway failure", exception);
        return problem(HttpStatus.BAD_GATEWAY, "PAYMENT_GATEWAY_UNAVAILABLE",
                "The payment provider did not respond. Sending the same request again is safe.");
    }

    /** A bug, not a client error: logged in full, answered in the same format without internal details. */
    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpectedException(Exception exception) {
        log.error("Unexpected error", exception);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, INTERNAL_ERROR, "Something went wrong on our side.");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException exception,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        String detail = exception.getBindingResult().getFieldErrors().stream()
                .map(ApiExceptionHandler::describe)
                .sorted()
                .collect(Collectors.joining("; "));
        return ResponseEntity.badRequest().body(problem(HttpStatus.BAD_REQUEST, ValidationException.ERROR_CODE, detail));
    }

    /** Gives Spring's own errors (unreadable JSON, missing header, ...) an errorCode like every other error. */
    @Override
    protected ResponseEntity<Object> createResponseEntity(Object body, HttpHeaders headers, HttpStatusCode statusCode,
                                                          WebRequest request) {
        if (body instanceof ProblemDetail problem) {
            problem.setProperty(ERROR_CODE, errorCodeFor(statusCode));
        }
        return super.createResponseEntity(body, headers, statusCode, request);
    }

    private static String errorCodeFor(HttpStatusCode statusCode) {
        if (statusCode.is5xxServerError()) {
            return INTERNAL_ERROR;
        }
        return statusCode.isSameCodeAs(HttpStatus.NOT_FOUND) ? "NOT_FOUND" : "INVALID_REQUEST";
    }

    private static String describe(FieldError fieldError) {
        return fieldError.isBindingFailure()
                ? fieldError.getField() + " has an invalid value"
                : fieldError.getField() + " " + fieldError.getDefaultMessage();
    }

    private static ProblemDetail problem(HttpStatus status, String errorCode, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty(ERROR_CODE, errorCode);
        return problem;
    }
}
