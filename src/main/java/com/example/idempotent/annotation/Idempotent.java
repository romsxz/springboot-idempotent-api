package com.example.idempotent.annotation;

import java.lang.annotation.*;

/**
 * Marks a controller method as idempotent.
 *
 * When applied, the IdempotencyAspect intercepts every request to that method and:
 *  1. Requires an "Idempotency-Key" header (unless required=false)
 *  2. Checks the database for a prior execution under that key
 *  3. If COMPLETED — returns the cached response immediately (no re-execution)
 *  4. If IN_PROGRESS — returns HTTP 409 Conflict (prevents concurrent duplicates)
 *  5. If not found — processes normally, then stores the response for future replays
 *
 * Usage:
 * <pre>
 *   {@literal @}PostMapping("/payments")
 *   {@literal @}Idempotent
 *   public ResponseEntity<ApiResponse<PaymentResponse>> createPayment(...) { ... }
 * </pre>
 *
 * Industry adoption:
 *  - Stripe: Idempotency-Key header on all POST requests
 *  - PayPal: PayPal-Request-Id header
 *  - Adyen: reference field + unique PSP reference
 *  - AWS: ClientToken on mutating API calls
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Idempotent {

    /**
     * Hours until the idempotency record expires and can be cleaned up.
     * After expiry, the same key can be reused for a fresh request.
     * Default: 24 hours (matches Stripe's policy).
     */
    int expirationHours() default 24;

    /**
     * Whether the Idempotency-Key header is mandatory.
     * When true (default), a missing key triggers HTTP 400.
     * When false, requests without a key are processed normally without idempotency protection.
     */
    boolean required() default true;
}
