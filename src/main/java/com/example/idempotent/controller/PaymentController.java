package com.example.idempotent.controller;

import com.example.idempotent.annotation.Idempotent;
import com.example.idempotent.dto.request.PaymentRequest;
import com.example.idempotent.dto.response.ApiResponse;
import com.example.idempotent.dto.response.PaymentResponse;
import com.example.idempotent.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
@Tag(name = "Payments", description = "Payment processing API — demonstrates idempotency to prevent duplicate charges")
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping
    @Idempotent(expirationHours = 24)
    @Operation(
        summary = "Create a payment (IDEMPOTENT)",
        description = """
            Creates a new payment transaction. This endpoint is **idempotent**.

            ### How to use safely:
            1. Generate a unique UUID before sending the request: `UUID.randomUUID().toString()`
            2. Include it as the `Idempotency-Key` header
            3. If the request fails due to network issues, **reuse the same key** to retry
            4. The server guarantees only one payment is created per unique key

            ### Response headers:
            - `X-Idempotent-Replay: true` — present only when returning a cached response (not a fresh execution)

            ### Why this matters:
            Without idempotency, a network timeout followed by a retry would charge the customer twice.
            This pattern is used by **Stripe**, **PayPal**, and all major payment processors.
            """
    )
    @Parameter(
        name = "Idempotency-Key",
        in = ParameterIn.HEADER,
        required = true,
        description = "Unique key to prevent duplicate payments. Use a UUID. Same key = same result, no double charge.",
        schema = @Schema(type = "string", example = "550e8400-e29b-41d4-a716-446655440000")
    )
    @ApiResponses(value = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Payment created successfully"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Cached response — duplicate request with same Idempotency-Key"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Validation error or missing Idempotency-Key header"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Concurrent duplicate — original request still IN_PROGRESS")
    })
    public ResponseEntity<ApiResponse<PaymentResponse>> createPayment(
            @Valid @RequestBody PaymentRequest request) {
        PaymentResponse payment = paymentService.createPayment(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Payment created successfully", payment));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get payment by ID", description = "Retrieves a specific payment. GET is naturally idempotent — no key required.")
    @ApiResponses(value = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Payment found"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Payment not found")
    })
    public ResponseEntity<ApiResponse<PaymentResponse>> getPaymentById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Payment retrieved successfully", paymentService.getPaymentById(id)));
    }

    @GetMapping
    @Operation(summary = "Get all payments", description = "Returns a list of all payments.")
    public ResponseEntity<ApiResponse<List<PaymentResponse>>> getAllPayments() {
        return ResponseEntity.ok(ApiResponse.success("Payments retrieved successfully", paymentService.getAllPayments()));
    }

    @GetMapping("/customer/{customerId}")
    @Operation(summary = "Get payments by customer", description = "Returns all payments for a specific customer.")
    public ResponseEntity<ApiResponse<List<PaymentResponse>>> getPaymentsByCustomer(
            @PathVariable String customerId) {
        return ResponseEntity.ok(ApiResponse.success("Customer payments retrieved successfully",
                paymentService.getPaymentsByCustomer(customerId)));
    }
}
