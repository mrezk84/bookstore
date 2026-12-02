package com.example.books.dto;

import java.math.BigDecimal;

/** Datos de un libro en los listados. No expone el stock, solo si hay disponibilidad. */
public record BookSummaryResponse(
        Long id,
        String title,
        String author,
        BigDecimal price,
        String coverUrl,
        boolean available,
        CategoryResponse category) {
}
