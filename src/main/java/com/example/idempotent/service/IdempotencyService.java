package com.example.idempotent.service;

import com.example.idempotent.dto.response.IdempotencyRecordResponse;
import com.example.idempotent.entity.IdempotencyRecord;
import com.example.idempotent.enums.IdempotencyStatus;
import com.example.idempotent.exception.ResourceNotFoundException;
import com.example.idempotent.repository.IdempotencyRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Core service that manages the lifecycle of idempotency records.
 *
 * Each record represents a unique client request identified by its Idempotency-Key.
 * The service enforces exactly-once processing by:
 *   1. Creating an IN_PROGRESS record before processing begins
 *   2. Storing the response when processing completes (COMPLETED)
 *   3. Recording the error when processing fails (FAILED)
 *
 * Using REQUIRES_NEW propagation ensures that idempotency records are always
 * persisted independently — even if the surrounding business transaction rolls back.
 * This is critical: without it, a DB rollback would erase the idempotency lock,
 * allowing the same request to be processed again.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IdempotencyService {

    private final IdempotencyRecordRepository repository;

    @Transactional(readOnly = true)
    public Optional<IdempotencyRecord> findByKey(String idempotencyKey) {
        return repository.findByIdempotencyKey(idempotencyKey);
    }

    /**
     * Creates a new idempotency record in IN_PROGRESS state.
     * Called before the actual business logic executes.
     *
     * Uses REQUIRES_NEW so this commit is independent of the outer transaction.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public IdempotencyRecord createInProgress(String idempotencyKey, String requestMethod,
                                               String requestPath, int expirationHours) {
        log.debug("Creating IN_PROGRESS idempotency record for key: {}", idempotencyKey);
        IdempotencyRecord record = IdempotencyRecord.builder()
                .idempotencyKey(idempotencyKey)
                .requestMethod(requestMethod)
                .requestPath(requestPath)
                .status(IdempotencyStatus.IN_PROGRESS)
                .expiresAt(LocalDateTime.now().plusHours(expirationHours))
                .build();
        return repository.save(record);
    }

    /**
     * Marks the record as COMPLETED and caches the response body.
     * Subsequent requests with the same key will receive this cached response.
     *
     * Uses REQUIRES_NEW to guarantee the response is persisted even if a
     * broader business transaction is rolled back later.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public IdempotencyRecord markCompleted(String idempotencyKey, String responseBody, int httpStatus) {
        log.debug("Marking idempotency record as COMPLETED for key: {}", idempotencyKey);
        IdempotencyRecord record = repository.findByIdempotencyKey(idempotencyKey)
                .orElseThrow(() -> new ResourceNotFoundException("Idempotency record not found: " + idempotencyKey));
        record.setStatus(IdempotencyStatus.COMPLETED);
        record.setResponseBody(responseBody);
        record.setHttpStatus(httpStatus);
        return repository.save(record);
    }

    /**
     * Marks the record as FAILED and stores the error message.
     * Design decision: FAILED records can be retried (the record is re-created on the next attempt).
     * Some systems prefer to keep FAILED keys permanently to surface errors.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public IdempotencyRecord markFailed(String idempotencyKey, String errorMessage) {
        log.debug("Marking idempotency record as FAILED for key: {}", idempotencyKey);
        return repository.findByIdempotencyKey(idempotencyKey)
                .map(record -> {
                    record.setStatus(IdempotencyStatus.FAILED);
                    record.setErrorMessage(errorMessage);
                    return repository.save(record);
                })
                .orElseGet(() -> {
                    log.warn("Cannot mark as FAILED — record not found for key: {}", idempotencyKey);
                    return null;
                });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void deleteByKey(String idempotencyKey) {
        repository.deleteByIdempotencyKey(idempotencyKey);
    }

    @Transactional
    public int cleanupExpiredRecords() {
        int deleted = repository.deleteExpiredRecords(LocalDateTime.now());
        log.info("Cleaned up {} expired idempotency records", deleted);
        return deleted;
    }

    @Transactional(readOnly = true)
    public IdempotencyRecordResponse getRecordByKey(String idempotencyKey) {
        IdempotencyRecord record = repository.findByIdempotencyKey(idempotencyKey)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Idempotency record not found for key: " + idempotencyKey));
        return mapToResponse(record);
    }

    private IdempotencyRecordResponse mapToResponse(IdempotencyRecord record) {
        return IdempotencyRecordResponse.builder()
                .id(record.getId())
                .idempotencyKey(record.getIdempotencyKey())
                .requestMethod(record.getRequestMethod())
                .requestPath(record.getRequestPath())
                .httpStatus(record.getHttpStatus())
                .status(record.getStatus())
                .errorMessage(record.getErrorMessage())
                .expiresAt(record.getExpiresAt())
                .createdAt(record.getCreatedAt())
                .updatedAt(record.getUpdatedAt())
                .build();
    }
}
