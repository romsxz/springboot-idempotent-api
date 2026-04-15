package com.example.idempotent.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Request payload for creating an order")
public class OrderRequest {

    @NotBlank(message = "Customer ID is required")
    @Schema(description = "Unique customer identifier", example = "CUST-12345")
    private String customerId;

    @NotBlank(message = "Product ID is required")
    @Schema(description = "Product identifier", example = "PROD-789")
    private String productId;

    @NotBlank(message = "Product name is required")
    @Schema(description = "Name of the product", example = "Wireless Headphones Pro")
    private String productName;

    @NotNull(message = "Quantity is required")
    @Min(value = 1, message = "Quantity must be at least 1")
    @Schema(description = "Number of units ordered", example = "2")
    private Integer quantity;

    @NotNull(message = "Unit price is required")
    @DecimalMin(value = "0.01", message = "Unit price must be greater than 0")
    @Schema(description = "Price per unit", example = "149.99")
    private BigDecimal unitPrice;

    @NotBlank(message = "Currency is required")
    @Size(min = 3, max = 3, message = "Currency must be a 3-letter ISO code")
    @Schema(description = "ISO 4217 currency code", example = "USD")
    private String currency;

    @Schema(description = "Delivery shipping address", example = "123 Main St, New York, NY 10001")
    private String shippingAddress;
}
