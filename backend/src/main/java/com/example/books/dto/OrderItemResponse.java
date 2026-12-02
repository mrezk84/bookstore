package com.example.books.dto;

import java.math.BigDecimal;

public record OrderItemResponse(
        Long bookId, String title, BigDecimal unitPrice, int quantity, BigDecimal subtotal) {
}
