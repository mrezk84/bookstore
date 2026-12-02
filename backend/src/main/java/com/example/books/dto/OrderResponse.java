package com.example.books.dto;

import com.example.books.model.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
        Long id,
        OrderStatus status,
        BigDecimal total,
        Instant createdAt,
        String shippingName,
        String shippingAddress,
        List<OrderItemResponse> items) {
}
