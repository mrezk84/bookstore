package com.example.books.dto;

import com.example.books.model.OrderStatus;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** {@code customerEmail} solo se informa en las rutas del administrador. */
public record OrderResponse(
        Long id,
        OrderStatus status,
        BigDecimal total,
        Instant createdAt,
        @JsonInclude(JsonInclude.Include.NON_NULL) String customerEmail,
        String shippingName,
        String shippingAddress,
        List<OrderItemResponse> items) {
}
