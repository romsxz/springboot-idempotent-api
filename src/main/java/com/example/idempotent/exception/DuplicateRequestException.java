package com.example.idempotent.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Thrown when a request arrives with an Idempotency-Key that is currently
 * IN_PROGRESS — meaning the original request is still being processed.
 *
 * This prevents concurrent duplicate execution and signals the client to
 * wait and retry. HTTP 409 Conflict is the appropriate status code here.
 *
 * Industry standard: Stripe, PayPal and Adyen all return 409 for concurrent
 * requests carrying the same idempotency key.
 */
@ResponseStatus(HttpStatus.CONFLICT)
public class DuplicateRequestException extends RuntimeException {

    public DuplicateRequestException(String message) {
        super(message);
    }
}
