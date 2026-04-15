package com.example.idempotent.enums;

/**
 * Represents the lifecycle state of an idempotency record.
 *
 * IN_PROGRESS: The original request is still being processed.
 *              A concurrent duplicate should receive a 409 Conflict.
 *
 * COMPLETED:   The original request finished successfully.
 *              Any replay should return the same cached response.
 *
 * FAILED:      The original request encountered an error.
 *              Policy may allow retry (key deleted and reprocessed).
 */
public enum IdempotencyStatus {
    IN_PROGRESS,
    COMPLETED,
    FAILED
}
