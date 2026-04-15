package com.example.idempotent.dto.response;

import com.example.idempotent.enums.PaymentStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Payment details response")
public class PaymentResponse {

    @Schema(description = "Auto-generated payment ID", example = "1")
    private Long id;

    @Schema(description = "Customer identifier", example = "CUST-12345")
    private String customerId;

    @Schema(description = "Payment amount", example = "250.00")
    private BigDecimal amount;

    @Schema(description = "Currency code", example = "USD")
    private String currency;

    @Schema(description = "Payment description", example = "Subscription fee for Pro plan")
    private String description;

    @Schema(description = "Payment method used", example = "CREDIT_CARD")
    private String paymentMethod;

    @Schema(description = "Current payment status", example = "COMPLETED")
    private PaymentStatus status;

    @Schema(description = "Unique transaction identifier", example = "TXN-A1B2C3D4")
    private String transactionId;

    @Schema(description = "Payment creation timestamp")
    private LocalDateTime createdAt;

    @Schema(description = "Last update timestamp")
    private LocalDateTime updatedAt;
}
