package com.example.idempotent.dto.response;

import com.example.idempotent.enums.OrderStatus;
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
@Schema(description = "Order details response")
public class OrderResponse {

    @Schema(description = "Auto-generated order ID", example = "1")
    private Long id;

    @Schema(description = "Customer identifier", example = "CUST-12345")
    private String customerId;

    @Schema(description = "Product identifier", example = "PROD-789")
    private String productId;

    @Schema(description = "Product name", example = "Wireless Headphones Pro")
    private String productName;

    @Schema(description = "Quantity ordered", example = "2")
    private Integer quantity;

    @Schema(description = "Price per unit", example = "149.99")
    private BigDecimal unitPrice;

    @Schema(description = "Total order amount", example = "299.98")
    private BigDecimal totalAmount;

    @Schema(description = "Currency code", example = "USD")
    private String currency;

    @Schema(description = "Current order status", example = "CONFIRMED")
    private OrderStatus status;

    @Schema(description = "Unique order reference", example = "ORD-F1E2D3C4")
    private String orderReference;

    @Schema(description = "Shipping address", example = "123 Main St, New York, NY 10001")
    private String shippingAddress;

    @Schema(description = "Order creation timestamp")
    private LocalDateTime createdAt;

    @Schema(description = "Last update timestamp")
    private LocalDateTime updatedAt;
}
