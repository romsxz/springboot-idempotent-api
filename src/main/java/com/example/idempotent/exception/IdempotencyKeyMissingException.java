package com.example.idempotent.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Thrown when a request to an @Idempotent endpoint is missing the
 * required Idempotency-Key header.
 *
 * Industry standard: Stripe returns HTTP 400 with error code "idempotency_key_missing"
 * when the header is absent on endpoints that require it.
 */
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class IdempotencyKeyMissingException extends RuntimeException {

    public IdempotencyKeyMissingException(String message) {
        super(message);
    }
}
