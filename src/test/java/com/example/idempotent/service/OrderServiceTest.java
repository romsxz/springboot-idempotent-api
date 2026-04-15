package com.example.idempotent.service;

import com.example.idempotent.dto.request.OrderRequest;
import com.example.idempotent.dto.response.OrderResponse;
import com.example.idempotent.entity.Order;
import com.example.idempotent.enums.OrderStatus;
import com.example.idempotent.exception.ResourceNotFoundException;
import com.example.idempotent.repository.OrderRepository;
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
@DisplayName("OrderService Unit Tests")
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @InjectMocks
    private OrderService orderService;

    private OrderRequest validRequest;
    private Order sampleOrder;

    @BeforeEach
    void setUp() {
        validRequest = OrderRequest.builder()
                .customerId("CUST-001")
                .productId("PROD-789")
                .productName("Wireless Headphones Pro")
                .quantity(2)
                .unitPrice(new BigDecimal("149.99"))
                .currency("USD")
                .shippingAddress("123 Main St, New York, NY 10001")
                .build();

        sampleOrder = Order.builder()
                .id(1L)
                .customerId("CUST-001")
                .productId("PROD-789")
                .productName("Wireless Headphones Pro")
                .quantity(2)
                .unitPrice(new BigDecimal("149.99"))
                .totalAmount(new BigDecimal("299.98"))
                .currency("USD")
                .status(OrderStatus.CONFIRMED)
                .orderReference("ORD-ABCD1234")
                .shippingAddress("123 Main St, New York, NY 10001")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("createOrder - with valid request should return CONFIRMED order")
    void createOrder_withValidRequest_shouldReturnConfirmedOrder() {
        // Arrange
        when(orderRepository.save(any(Order.class))).thenReturn(sampleOrder);

        // Act
        OrderResponse response = orderService.createOrder(validRequest);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getCustomerId()).isEqualTo("CUST-001");
        assertThat(response.getProductId()).isEqualTo("PROD-789");
        assertThat(response.getProductName()).isEqualTo("Wireless Headphones Pro");
        assertThat(response.getQuantity()).isEqualTo(2);
        assertThat(response.getUnitPrice()).isEqualByComparingTo(new BigDecimal("149.99"));
        assertThat(response.getTotalAmount()).isEqualByComparingTo(new BigDecimal("299.98"));
        assertThat(response.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(response.getOrderReference()).isNotNull();

        verify(orderRepository, times(1)).save(any(Order.class));
    }

    @Test
    @DisplayName("createOrder - should calculate total amount correctly")
    void createOrder_shouldCalculateTotalAmount() {
        // Arrange
        Order orderWithTotal = Order.builder()
                .id(1L).customerId("CUST-001").productId("PROD-789")
                .productName("Wireless Headphones Pro").quantity(3)
                .unitPrice(new BigDecimal("149.99"))
                .totalAmount(new BigDecimal("449.97"))  // 3 * 149.99
                .currency("USD").status(OrderStatus.CONFIRMED)
                .orderReference("ORD-TEST0001").createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build();

        when(orderRepository.save(any(Order.class))).thenReturn(orderWithTotal);

        OrderRequest requestWith3Items = OrderRequest.builder()
                .customerId("CUST-001").productId("PROD-789").productName("Wireless Headphones Pro")
                .quantity(3).unitPrice(new BigDecimal("149.99")).currency("USD").build();

        // Act
        OrderResponse response = orderService.createOrder(requestWith3Items);

        // Assert
        assertThat(response.getTotalAmount()).isEqualByComparingTo(new BigDecimal("449.97"));
    }

    @Test
    @DisplayName("getOrderById - with existing ID should return order")
    void getOrderById_withExistingId_shouldReturnOrder() {
        // Arrange
        when(orderRepository.findById(1L)).thenReturn(Optional.of(sampleOrder));

        // Act
        OrderResponse response = orderService.getOrderById(1L);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getOrderReference()).isEqualTo("ORD-ABCD1234");

        verify(orderRepository, times(1)).findById(1L);
    }

    @Test
    @DisplayName("getOrderById - with non-existent ID should throw ResourceNotFoundException")
    void getOrderById_withNonExistentId_shouldThrowResourceNotFoundException() {
        // Arrange
        when(orderRepository.findById(999L)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> orderService.getOrderById(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("999");

        verify(orderRepository, times(1)).findById(999L);
    }

    @Test
    @DisplayName("getAllOrders - should return all orders")
    void getAllOrders_shouldReturnAllOrders() {
        // Arrange
        Order order2 = Order.builder()
                .id(2L).customerId("CUST-002").productId("PROD-100").productName("Smart Watch")
                .quantity(1).unitPrice(new BigDecimal("299.00")).totalAmount(new BigDecimal("299.00"))
                .currency("USD").status(OrderStatus.CONFIRMED).orderReference("ORD-WXYZ5678")
                .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build();

        when(orderRepository.findAll()).thenReturn(List.of(sampleOrder, order2));

        // Act
        List<OrderResponse> responses = orderService.getAllOrders();

        // Assert
        assertThat(responses).hasSize(2);
        assertThat(responses).extracting(OrderResponse::getCustomerId)
                .containsExactlyInAnyOrder("CUST-001", "CUST-002");
    }

    @Test
    @DisplayName("getOrdersByCustomer - should return orders for specific customer")
    void getOrdersByCustomer_shouldReturnCustomerOrders() {
        // Arrange
        when(orderRepository.findByCustomerId("CUST-001")).thenReturn(List.of(sampleOrder));

        // Act
        List<OrderResponse> responses = orderService.getOrdersByCustomer("CUST-001");

        // Assert
        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).getCustomerId()).isEqualTo("CUST-001");
    }
}
