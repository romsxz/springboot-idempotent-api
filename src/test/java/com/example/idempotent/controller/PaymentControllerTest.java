package com.example.idempotent.controller;

import com.example.idempotent.dto.request.PaymentRequest;
import com.example.idempotent.repository.IdempotencyRecordRepository;
import com.example.idempotent.repository.PaymentRepository;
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

/**
 * Integration tests for PaymentController.
 *
 * These tests load the full Spring context (including the IdempotencyAspect)
 * to verify the complete idempotency flow end-to-end:
 *
 *  1. First request → processes, returns 201, creates idempotency record
 *  2. Duplicate request (same key) → returns CACHED 201 with X-Idempotent-Replay header
 *  3. Missing key → returns 400
 *  4. Invalid body → returns 400 with field errors
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("PaymentController Integration Tests")
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private IdempotencyRecordRepository idempotencyRecordRepository;

    private PaymentRequest validRequest;

    @BeforeEach
    void setUp() {
        idempotencyRecordRepository.deleteAll();
        paymentRepository.deleteAll();

        validRequest = PaymentRequest.builder()
                .customerId("CUST-001")
                .amount(new BigDecimal("250.00"))
                .currency("USD")
                .description("Integration test payment")
                .paymentMethod("CREDIT_CARD")
                .build();
    }

    @Test
    @DisplayName("POST /payments - first request with new key should return 201 Created")
    void createPayment_firstRequest_shouldReturn201() throws Exception {
        String idempotencyKey = UUID.randomUUID().toString();

        mockMvc.perform(post("/api/v1/payments")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isCreated())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Payment created successfully"))
                .andExpect(jsonPath("$.data.customerId").value("CUST-001"))
                .andExpect(jsonPath("$.data.amount").value(250.00))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.transactionId").isNotEmpty())
                .andExpect(header().doesNotExist("X-Idempotent-Replay"));
    }

    @Test
    @DisplayName("POST /payments - duplicate request with same key should return cached response")
    void createPayment_duplicateRequest_shouldReturnCachedResponse() throws Exception {
        String idempotencyKey = UUID.randomUUID().toString();
        String requestJson = objectMapper.writeValueAsString(validRequest);

        // First request — processes normally
        MvcResult firstResult = mockMvc.perform(post("/api/v1/payments")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isCreated())
                .andReturn();

        // Second request with the same idempotency key — must return cached response
        MvcResult secondResult = mockMvc.perform(post("/api/v1/payments")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Idempotent-Replay", "true"))
                .andReturn();

        // Both responses must be identical (same payment ID = no duplicate creation)
        String firstBody = firstResult.getResponse().getContentAsString();
        String secondBody = secondResult.getResponse().getContentAsString();
        assertThat(secondBody).isEqualTo(firstBody);

        // Only ONE payment record should exist in the database
        assertThat(paymentRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("POST /payments - third duplicate request should also return cached response")
    void createPayment_thirdDuplicateRequest_shouldAlsoReturnCachedResponse() throws Exception {
        String idempotencyKey = UUID.randomUUID().toString();
        String requestJson = objectMapper.writeValueAsString(validRequest);

        // First request
        MvcResult firstResult = mockMvc.perform(post("/api/v1/payments")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isCreated())
                .andReturn();

        String firstBody = firstResult.getResponse().getContentAsString();

        // Second and third requests must all return the same cached response
        for (int i = 0; i < 2; i++) {
            MvcResult replayResult = mockMvc.perform(post("/api/v1/payments")
                            .header("Idempotency-Key", idempotencyKey)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(requestJson))
                    .andExpect(status().isCreated())
                    .andExpect(header().string("X-Idempotent-Replay", "true"))
                    .andReturn();

            assertThat(replayResult.getResponse().getContentAsString()).isEqualTo(firstBody);
        }

        // Prove only 1 payment was ever created
        assertThat(paymentRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("POST /payments - different keys should create separate payments")
    void createPayment_withDifferentKeys_shouldCreateSeparatePayments() throws Exception {
        String key1 = UUID.randomUUID().toString();
        String key2 = UUID.randomUUID().toString();

        mockMvc.perform(post("/api/v1/payments")
                        .header("Idempotency-Key", key1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/payments")
                        .header("Idempotency-Key", key2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isCreated());

        // Two different keys → two separate payments
        assertThat(paymentRepository.count()).isEqualTo(2);
    }

    @Test
    @DisplayName("POST /payments - missing Idempotency-Key header should return 400")
    void createPayment_missingIdempotencyKey_shouldReturn400() throws Exception {
        mockMvc.perform(post("/api/v1/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("IDEMPOTENCY_KEY_MISSING"));
    }

    @Test
    @DisplayName("POST /payments - invalid request body should return 400 with field errors")
    void createPayment_invalidRequest_shouldReturn400WithFieldErrors() throws Exception {
        PaymentRequest invalidRequest = PaymentRequest.builder()
                .customerId("")           // blank — invalid
                .amount(new BigDecimal("-10.00"))  // negative — invalid
                .currency("USDD")        // too long — invalid
                .paymentMethod("")        // blank — invalid
                .build();

        mockMvc.perform(post("/api/v1/payments")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors").exists());
    }

    @Test
    @DisplayName("GET /payments/{id} - with existing ID should return 200")
    void getPaymentById_withExistingId_shouldReturn200() throws Exception {
        // Create a payment first
        String idempotencyKey = UUID.randomUUID().toString();
        MvcResult createResult = mockMvc.perform(post("/api/v1/payments")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isCreated())
                .andReturn();

        // Extract the payment ID from the response
        String responseBody = createResult.getResponse().getContentAsString();
        Long paymentId = objectMapper.readTree(responseBody).path("data").path("id").asLong();

        // Retrieve by ID
        mockMvc.perform(get("/api/v1/payments/{id}", paymentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(paymentId))
                .andExpect(jsonPath("$.data.customerId").value("CUST-001"));
    }

    @Test
    @DisplayName("GET /payments/{id} - with non-existent ID should return 404")
    void getPaymentById_withNonExistentId_shouldReturn404() throws Exception {
        mockMvc.perform(get("/api/v1/payments/{id}", 99999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    @DisplayName("GET /payments - should return all payments")
    void getAllPayments_shouldReturn200WithList() throws Exception {
        mockMvc.perform(get("/api/v1/payments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray());
    }
}
