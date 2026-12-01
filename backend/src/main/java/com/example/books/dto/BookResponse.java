package com.example.books.dto;

import java.math.BigDecimal;

public record BookResponse(
        Long id,
        String title,
        String author,
        BigDecimal price,
        String coverUrl,
        boolean available,
        CategoryResponse category,
        String isbn,
        String description,
        int stock,
        boolean enabled) {
}
