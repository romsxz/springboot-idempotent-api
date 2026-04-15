package com.example.idempotent.dto.response;

import com.example.idempotent.enums.IdempotencyStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Idempotency record details for debugging and audit")
public class IdempotencyRecordResponse {

    @Schema(description = "Record ID", example = "1")
    private Long id;

    @Schema(description = "The idempotency key sent by the client", example = "550e8400-e29b-41d4-a716-446655440000")
    private String idempotencyKey;

    @Schema(description = "HTTP method of the original request", example = "POST")
    private String requestMethod;

    @Schema(description = "Path of the original request", example = "/api/v1/payments")
    private String requestPath;

    @Schema(description = "HTTP status code of the stored response", example = "201")
    private Integer httpStatus;

    @Schema(description = "Processing status", example = "COMPLETED")
    private IdempotencyStatus status;

    @Schema(description = "Error message if status is FAILED")
    private String errorMessage;

    @Schema(description = "When this record expires and can be cleaned up")
    private LocalDateTime expiresAt;

    @Schema(description = "When the record was created")
    private LocalDateTime createdAt;

    @Schema(description = "When the record was last updated")
    private LocalDateTime updatedAt;
}
