package com.example.books.dto;

import com.example.books.model.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record OrderSummaryResponse(Long id, OrderStatus status, BigDecimal total, Instant createdAt) {
}
