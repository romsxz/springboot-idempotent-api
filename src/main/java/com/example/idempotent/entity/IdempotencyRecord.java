package com.example.idempotent.entity;

import com.example.idempotent.enums.IdempotencyStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Stores idempotency metadata for each unique request key.
 *
 * Industry standard: used by Stripe, PayPal, Adyen, and other payment processors
 * to guarantee exactly-once semantics for non-idempotent operations.
 *
 * Lifecycle:
 *   1. Client sends Idempotency-Key header
 *   2. Server creates this record with status=IN_PROGRESS
 *   3. On success -> status=COMPLETED, responseBody cached
 *   4. On failure -> status=FAILED, errorMessage stored
 *   5. Duplicate requests check this record before processing
 */
@Entity
@Table(
    name = "idempotency_records",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_idempotency_key",
        columnNames = "idempotency_key"
    )
)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IdempotencyRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "idempotency_key", nullable = false, unique = true)
    private String idempotencyKey;

    @Column(name = "request_method", length = 10)
    private String requestMethod;

    @Column(name = "request_path")
    private String requestPath;

    @Column(name = "response_body", columnDefinition = "TEXT")
    private String responseBody;

    @Column(name = "http_status")
    private Integer httpStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private IdempotencyStatus status;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
