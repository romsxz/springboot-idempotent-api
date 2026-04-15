package com.example.idempotent.controller;

import com.example.idempotent.annotation.Idempotent;
import com.example.idempotent.dto.request.OrderRequest;
import com.example.idempotent.dto.response.ApiResponse;
import com.example.idempotent.dto.response.OrderResponse;
import com.example.idempotent.service.OrderService;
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
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
@Tag(name = "Orders", description = "Order management API — demonstrates idempotency to prevent duplicate orders")
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    @Idempotent(expirationHours = 24)
    @Operation(
        summary = "Create an order (IDEMPOTENT)",
        description = """
            Creates a new order. This endpoint is **idempotent**.

            ### How idempotency protects order creation:
            - User clicks "Place Order" and the browser freezes — client retries with the **same key**
            - Mobile app loses connectivity mid-request — app retries with the **same key**
            - Load balancer timeout causes a retry — proxy retries with the **same key**

            In all cases, only **one order** is created in the system.

            ### Response headers:
            - `X-Idempotent-Replay: true` — indicates this is a cached/replayed response
            """
    )
    @Parameter(
        name = "Idempotency-Key",
        in = ParameterIn.HEADER,
        required = true,
        description = "Unique key per order attempt. Use UUID. Retrying with the same key returns the original order.",
        schema = @Schema(type = "string", example = "a1b2c3d4-e5f6-7890-abcd-ef1234567890")
    )
    @ApiResponses(value = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Order created successfully"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Cached response — duplicate request with same Idempotency-Key"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Validation error or missing Idempotency-Key header"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Concurrent duplicate — original request still IN_PROGRESS")
    })
    public ResponseEntity<ApiResponse<OrderResponse>> createOrder(@Valid @RequestBody OrderRequest request) {
        OrderResponse order = orderService.createOrder(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Order created successfully", order));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get order by ID", description = "Retrieves a specific order by its ID.")
    @ApiResponses(value = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Order found"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Order not found")
    })
    public ResponseEntity<ApiResponse<OrderResponse>> getOrderById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Order retrieved successfully", orderService.getOrderById(id)));
    }

    @GetMapping
    @Operation(summary = "Get all orders", description = "Returns a list of all orders.")
    public ResponseEntity<ApiResponse<List<OrderResponse>>> getAllOrders() {
        return ResponseEntity.ok(ApiResponse.success("Orders retrieved successfully", orderService.getAllOrders()));
    }

    @GetMapping("/customer/{customerId}")
    @Operation(summary = "Get orders by customer", description = "Returns all orders for a specific customer.")
    public ResponseEntity<ApiResponse<List<OrderResponse>>> getOrdersByCustomer(@PathVariable String customerId) {
        return ResponseEntity.ok(ApiResponse.success("Customer orders retrieved successfully",
                orderService.getOrdersByCustomer(customerId)));
    }
}
