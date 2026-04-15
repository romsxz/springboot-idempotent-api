package com.example.idempotent.repository;

import com.example.idempotent.entity.Order;
import com.example.idempotent.enums.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

    List<Order> findByCustomerId(String customerId);

    Optional<Order> findByOrderReference(String orderReference);

    List<Order> findByStatus(OrderStatus status);
}
