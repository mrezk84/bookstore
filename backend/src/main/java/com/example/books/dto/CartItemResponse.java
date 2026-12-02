package com.example.books.dto;

import java.math.BigDecimal;

/** {@code available}: el libro está habilitado y el stock cubre la cantidad del carrito. */
public record CartItemResponse(
        Long bookId,
        String title,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal subtotal,
        int stock,
        boolean available) {
}
