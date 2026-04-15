package com.example.idempotent.controller;

import com.example.idempotent.dto.request.OrderRequest;
import com.example.idempotent.repository.IdempotencyRecordRepository;
import com.example.idempotent.repository.OrderRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("OrderController Integration Tests")
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private IdempotencyRecordRepository idempotencyRecordRepository;

    private OrderRequest validRequest;

    @BeforeEach
    void setUp() {
        idempotencyRecordRepository.deleteAll();
        orderRepository.deleteAll();

        validRequest = OrderRequest.builder()
                .customerId("CUST-001")
                .productId("PROD-789")
                .productName("Wireless Headphones Pro")
                .quantity(2)
                .unitPrice(new BigDecimal("149.99"))
                .currency("USD")
                .shippingAddress("123 Main St, New York, NY 10001")
                .build();
    }

    @Test
    @DisplayName("POST /orders - first request with new key should return 201 Created")
    void createOrder_firstRequest_shouldReturn201() throws Exception {
        String idempotencyKey = UUID.randomUUID().toString();

        mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Order created successfully"))
                .andExpect(jsonPath("$.data.customerId").value("CUST-001"))
                .andExpect(jsonPath("$.data.productName").value("Wireless Headphones Pro"))
                .andExpect(jsonPath("$.data.quantity").value(2))
                .andExpect(jsonPath("$.data.totalAmount").value(299.98))
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.data.orderReference").isNotEmpty())
                .andExpect(header().doesNotExist("X-Idempotent-Replay"));
    }

    @Test
    @DisplayName("POST /orders - duplicate request with same key should return cached response")
    void createOrder_duplicateRequest_shouldReturnCachedResponse() throws Exception {
        String idempotencyKey = UUID.randomUUID().toString();
        String requestJson = objectMapper.writeValueAsString(validRequest);

        // First request
        MvcResult firstResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isCreated())
                .andReturn();

        // Duplicate request — should get cached response
        MvcResult secondResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Idempotent-Replay", "true"))
                .andReturn();

        // Response bodies are identical
        assertThat(secondResult.getResponse().getContentAsString())
                .isEqualTo(firstResult.getResponse().getContentAsString());

        // Only one order created
        assertThat(orderRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("POST /orders - missing Idempotency-Key header should return 400")
    void createOrder_missingIdempotencyKey_shouldReturn400() throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("IDEMPOTENCY_KEY_MISSING"));
    }

    @Test
    @DisplayName("POST /orders - invalid request should return 400 with field errors")
    void createOrder_withInvalidRequest_shouldReturn400() throws Exception {
        OrderRequest invalidRequest = OrderRequest.builder()
                .customerId("")        // blank
                .productId("")         // blank
                .productName("")       // blank
                .quantity(0)           // less than 1
                .unitPrice(new BigDecimal("-5.00"))  // negative
                .currency("US")        // too short
                .build();

        mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors").exists());
    }

    @Test
    @DisplayName("GET /orders/{id} - with existing ID should return 200")
    void getOrderById_withExistingId_shouldReturn200() throws Exception {
        // Create an order first
        String idempotencyKey = UUID.randomUUID().toString();
        MvcResult createResult = mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isCreated())
                .andReturn();

        Long orderId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Retrieve by ID
        mockMvc.perform(get("/api/v1/orders/{id}", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(orderId))
                .andExpect(jsonPath("$.data.productName").value("Wireless Headphones Pro"));
    }

    @Test
    @DisplayName("GET /orders/{id} - with non-existent ID should return 404")
    void getOrderById_withNonExistentId_shouldReturn404() throws Exception {
        mockMvc.perform(get("/api/v1/orders/{id}", 88888L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    @DisplayName("GET /orders - should return all orders")
    void getAllOrders_shouldReturn200WithList() throws Exception {
        // Create two orders with different keys
        mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isCreated());

        OrderRequest request2 = OrderRequest.builder()
                .customerId("CUST-002").productId("PROD-100").productName("Smart Watch")
                .quantity(1).unitPrice(new BigDecimal("299.00")).currency("USD").build();

        mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request2)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(2));
    }
}
