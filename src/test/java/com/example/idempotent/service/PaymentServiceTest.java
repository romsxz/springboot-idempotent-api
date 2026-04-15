package com.example.idempotent.service;

import com.example.idempotent.dto.request.PaymentRequest;
import com.example.idempotent.dto.response.PaymentResponse;
import com.example.idempotent.entity.Payment;
import com.example.idempotent.enums.PaymentStatus;
import com.example.idempotent.exception.ResourceNotFoundException;
import com.example.idempotent.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("PaymentService Unit Tests")
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @InjectMocks
    private PaymentService paymentService;

    private PaymentRequest validRequest;
    private Payment samplePayment;

    @BeforeEach
    void setUp() {
        validRequest = PaymentRequest.builder()
                .customerId("CUST-001")
                .amount(new BigDecimal("250.00"))
                .currency("USD")
                .description("Test payment")
                .paymentMethod("CREDIT_CARD")
                .build();

        samplePayment = Payment.builder()
                .id(1L)
                .customerId("CUST-001")
                .amount(new BigDecimal("250.00"))
                .currency("USD")
                .description("Test payment")
                .paymentMethod("CREDIT_CARD")
                .status(PaymentStatus.COMPLETED)
                .transactionId("TXN-ABC12345")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("createPayment - should create and return a COMPLETED payment")
    void createPayment_withValidRequest_shouldReturnCompletedPayment() {
        // Arrange: first save returns PROCESSING state, second save returns COMPLETED
        Payment processingPayment = Payment.builder()
                .id(1L).customerId("CUST-001").amount(new BigDecimal("250.00"))
                .currency("USD").description("Test payment").paymentMethod("CREDIT_CARD")
                .status(PaymentStatus.PROCESSING).transactionId("TXN-ABC12345")
                .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build();

        when(paymentRepository.save(any(Payment.class)))
                .thenReturn(processingPayment)
                .thenReturn(samplePayment);

        // Act
        PaymentResponse response = paymentService.createPayment(validRequest);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getCustomerId()).isEqualTo("CUST-001");
        assertThat(response.getAmount()).isEqualByComparingTo(new BigDecimal("250.00"));
        assertThat(response.getCurrency()).isEqualTo("USD");
        assertThat(response.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(response.getTransactionId()).isNotNull();

        verify(paymentRepository, times(2)).save(any(Payment.class));
    }

    @Test
    @DisplayName("getPaymentById - with existing ID should return payment")
    void getPaymentById_withExistingId_shouldReturnPayment() {
        // Arrange
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(samplePayment));

        // Act
        PaymentResponse response = paymentService.getPaymentById(1L);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getCustomerId()).isEqualTo("CUST-001");
        assertThat(response.getTransactionId()).isEqualTo("TXN-ABC12345");

        verify(paymentRepository, times(1)).findById(1L);
    }

    @Test
    @DisplayName("getPaymentById - with non-existent ID should throw ResourceNotFoundException")
    void getPaymentById_withNonExistentId_shouldThrowResourceNotFoundException() {
        // Arrange
        when(paymentRepository.findById(99L)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> paymentService.getPaymentById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");

        verify(paymentRepository, times(1)).findById(99L);
    }

    @Test
    @DisplayName("getAllPayments - should return list of all payments")
    void getAllPayments_shouldReturnListOfPayments() {
        // Arrange
        Payment payment2 = Payment.builder()
                .id(2L).customerId("CUST-002").amount(new BigDecimal("100.00"))
                .currency("EUR").paymentMethod("BANK_TRANSFER").status(PaymentStatus.COMPLETED)
                .transactionId("TXN-XYZ99999").createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build();

        when(paymentRepository.findAll()).thenReturn(List.of(samplePayment, payment2));

        // Act
        List<PaymentResponse> responses = paymentService.getAllPayments();

        // Assert
        assertThat(responses).hasSize(2);
        assertThat(responses).extracting(PaymentResponse::getCustomerId)
                .containsExactlyInAnyOrder("CUST-001", "CUST-002");

        verify(paymentRepository, times(1)).findAll();
    }

    @Test
    @DisplayName("getAllPayments - with no payments should return empty list")
    void getAllPayments_withNoPayments_shouldReturnEmptyList() {
        // Arrange
        when(paymentRepository.findAll()).thenReturn(List.of());

        // Act
        List<PaymentResponse> responses = paymentService.getAllPayments();

        // Assert
        assertThat(responses).isEmpty();
    }

    @Test
    @DisplayName("getPaymentsByCustomer - should return payments for specific customer")
    void getPaymentsByCustomer_shouldReturnCustomerPayments() {
        // Arrange
        when(paymentRepository.findByCustomerId("CUST-001")).thenReturn(List.of(samplePayment));

        // Act
        List<PaymentResponse> responses = paymentService.getPaymentsByCustomer("CUST-001");

        // Assert
        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).getCustomerId()).isEqualTo("CUST-001");

        verify(paymentRepository, times(1)).findByCustomerId("CUST-001");
    }
}
