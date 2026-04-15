package com.example.idempotent.service;

import com.example.idempotent.dto.request.PaymentRequest;
import com.example.idempotent.dto.response.PaymentResponse;
import com.example.idempotent.entity.Payment;
import com.example.idempotent.enums.PaymentStatus;
import com.example.idempotent.exception.ResourceNotFoundException;
import com.example.idempotent.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;

    /**
     * Creates and processes a payment.
     *
     * This operation is intentionally NOT idempotent on its own — calling it twice
     * with the same data would charge the customer twice. The @Idempotent annotation
     * on the controller method wraps this in an idempotency check at the HTTP layer,
     * ensuring the payment is only processed once per unique Idempotency-Key.
     */
    @Transactional
    public PaymentResponse createPayment(PaymentRequest request) {
        log.info("Processing payment for customer: {} amount: {} {}",
                request.getCustomerId(), request.getAmount(), request.getCurrency());

        Payment payment = Payment.builder()
                .customerId(request.getCustomerId())
                .amount(request.getAmount())
                .currency(request.getCurrency())
                .description(request.getDescription())
                .paymentMethod(request.getPaymentMethod())
                .status(PaymentStatus.PROCESSING)
                .build();

        Payment saved = paymentRepository.save(payment);

        // Simulate payment gateway processing
        saved.setStatus(PaymentStatus.COMPLETED);
        saved = paymentRepository.save(saved);

        log.info("Payment completed successfully. TransactionId: {}", saved.getTransactionId());
        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPaymentById(Long id) {
        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payment", id));
        return mapToResponse(payment);
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> getAllPayments() {
        return paymentRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> getPaymentsByCustomer(String customerId) {
        return paymentRepository.findByCustomerId(customerId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    PaymentResponse mapToResponse(Payment payment) {
        return PaymentResponse.builder()
                .id(payment.getId())
                .customerId(payment.getCustomerId())
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .description(payment.getDescription())
                .paymentMethod(payment.getPaymentMethod())
                .status(payment.getStatus())
                .transactionId(payment.getTransactionId())
                .createdAt(payment.getCreatedAt())
                .updatedAt(payment.getUpdatedAt())
                .build();
    }
}
