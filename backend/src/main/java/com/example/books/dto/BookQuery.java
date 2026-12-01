package com.example.books.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** Parámetros de listado del catálogo. Todos son opcionales. */
public record BookQuery(
        @Size(max = 100) String q,
        Long categoryId,
        @Min(0) @Max(100_000) Integer page,
        @Min(1) @Max(100) Integer size,
        @Pattern(regexp = "(title|price|createdAt)(,(asc|desc))?",
                message = "usa title, price o createdAt, seguido opcionalmente de ,asc o ,desc")
        String sort) {

    private static final int DEFAULT_SIZE = 12;

    public Pageable pageable() {
        String[] parts = (sort == null ? "title" : sort).split(",");
        Sort.Direction direction = parts.length > 1 ? Sort.Direction.fromString(parts[1]) : Sort.Direction.ASC;
        // El id desempata para que la paginación sea estable
        Sort order = Sort.by(direction, parts[0]).and(Sort.by("id"));
        return PageRequest.of(page == null ? 0 : page, size == null ? DEFAULT_SIZE : size, order);
    }
}
