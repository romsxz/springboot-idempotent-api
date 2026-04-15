package com.example.idempotent.aspect;

import com.example.idempotent.annotation.Idempotent;
import com.example.idempotent.entity.IdempotencyRecord;
import com.example.idempotent.enums.IdempotencyStatus;
import com.example.idempotent.exception.DuplicateRequestException;
import com.example.idempotent.exception.IdempotencyKeyMissingException;
import com.example.idempotent.service.IdempotencyService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Optional;

/**
 * AOP Around advice that enforces idempotency on methods annotated with @Idempotent.
 *
 * Processing flow:
 * ┌─────────────────────────────────────────────────────────────────────────────────┐
 * │  Incoming Request                                                               │
 * │       │                                                                         │
 * │       ▼                                                                         │
 * │  Extract Idempotency-Key header                                                 │
 * │       │                                                                         │
 * │       ├── Missing & required=true ──► HTTP 400 (IDEMPOTENCY_KEY_MISSING)        │
 * │       │                                                                         │
 * │       ▼                                                                         │
 * │  Look up key in idempotency_records table                                       │
 * │       │                                                                         │
 * │       ├── Found, status=COMPLETED  ──► Return cached response + replay header   │
 * │       ├── Found, status=IN_PROGRESS ──► HTTP 409 (DUPLICATE_REQUEST)            │
 * │       ├── Found, status=FAILED     ──► Delete record, re-process as new         │
 * │       │                                                                         │
 * │       ▼                                                                         │
 * │  Create IN_PROGRESS record (separate DB transaction)                            │
 * │       │                                                                         │
 * │       ▼                                                                         │
 * │  Execute controller method (actual business logic)                              │
 * │       │                                                                         │
 * │       ├── Success ──► Mark COMPLETED, cache response body                       │
 * │       └── Error   ──► Mark FAILED, store error message, rethrow                 │
 * └─────────────────────────────────────────────────────────────────────────────────┘
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class IdempotencyAspect {

    public static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";
    public static final String IDEMPOTENCY_REPLAY_HEADER = "X-Idempotent-Replay";

    private final IdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;

    @Around("@annotation(idempotent)")
    public Object handleIdempotency(ProceedingJoinPoint joinPoint, Idempotent idempotent) throws Throwable {
        HttpServletRequest request = getCurrentRequest();
        String idempotencyKey = request.getHeader(IDEMPOTENCY_KEY_HEADER);
        String requestPath = request.getRequestURI();
        String requestMethod = request.getMethod();

        // Validate presence of the idempotency key
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            if (idempotent.required()) {
                throw new IdempotencyKeyMissingException(
                        "The 'Idempotency-Key' header is required for this endpoint. " +
                        "Generate a UUID (e.g. UUID.randomUUID()) and include it with every request. " +
                        "Reuse the same key to safely retry without duplicate side effects.");
            }
            // Key is optional and not provided — proceed without idempotency protection
            return joinPoint.proceed();
        }

        log.debug("Processing idempotency check for key: {} on {} {}", idempotencyKey, requestMethod, requestPath);

        // Check if this key has been seen before
        Optional<IdempotencyRecord> existingRecord = idempotencyService.findByKey(idempotencyKey);

        if (existingRecord.isPresent()) {
            IdempotencyRecord record = existingRecord.get();

            switch (record.getStatus()) {
                case COMPLETED -> {
                    // Exact-once semantics: return the cached response as-is
                    log.info("Idempotency cache HIT for key: {} — returning cached response (HTTP {})",
                            idempotencyKey, record.getHttpStatus());
                    return buildCachedResponse(record);
                }
                case IN_PROGRESS -> {
                    // Concurrent duplicate detected — reject with 409 Conflict
                    log.warn("Concurrent duplicate request detected for key: {} — request is IN_PROGRESS", idempotencyKey);
                    throw new DuplicateRequestException(
                            "A request with Idempotency-Key '" + idempotencyKey + "' is currently being processed. " +
                            "Please wait for the original request to complete before retrying.");
                }
                case FAILED -> {
                    // Allow retry for failed requests (design decision — can be changed to block retries)
                    log.info("Previous request FAILED for key: {} — allowing retry", idempotencyKey);
                    idempotencyService.deleteByKey(idempotencyKey);
                }
            }
        }

        // New request: create IN_PROGRESS record before processing
        idempotencyService.createInProgress(idempotencyKey, requestMethod, requestPath, idempotent.expirationHours());
        log.debug("Created IN_PROGRESS record for key: {}", idempotencyKey);

        try {
            // Execute the actual controller method
            Object result = joinPoint.proceed();

            // Cache the successful response
            if (result instanceof ResponseEntity<?> responseEntity) {
                String responseBody = objectMapper.writeValueAsString(responseEntity.getBody());
                int statusCode = responseEntity.getStatusCode().value();
                idempotencyService.markCompleted(idempotencyKey, responseBody, statusCode);
                log.debug("Cached response for key: {} with status: {}", idempotencyKey, statusCode);
            }

            return result;

        } catch (Exception ex) {
            idempotencyService.markFailed(idempotencyKey, ex.getMessage());
            log.error("Request FAILED for key: {} — {}", idempotencyKey, ex.getMessage());
            throw ex;
        }
    }

    /**
     * Reconstructs a ResponseEntity from the cached JSON body stored in the DB.
     *
     * The stored JSON is deserialized to Object (becomes a LinkedHashMap at runtime).
     * Spring MVC serializes this LinkedHashMap back to the exact same JSON the client
     * received originally — ensuring the replay is byte-for-byte identical in structure.
     *
     * The X-Idempotent-Replay: true header tells the client (and any middleware)
     * that this is a replayed response, not a fresh execution.
     */
    private ResponseEntity<Object> buildCachedResponse(IdempotencyRecord record) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.set(IDEMPOTENCY_REPLAY_HEADER, "true");

        HttpStatus status = HttpStatus.resolve(record.getHttpStatus());
        if (status == null) {
            status = HttpStatus.OK;
        }

        Object cachedBody = objectMapper.readValue(record.getResponseBody(), Object.class);
        return ResponseEntity.status(status).headers(headers).body(cachedBody);
    }

    private HttpServletRequest getCurrentRequest() {
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            throw new IllegalStateException(
                    "@Idempotent can only be used on Spring MVC controller methods within a web request context.");
        }
        return attributes.getRequest();
    }
}
