package com.example.books.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Pageable;

/** Parámetros de listado del administrador: los del catálogo más el filtro por estado. */
public record AdminBookQuery(
        @Size(max = 100) String q,
        Long categoryId,
        Boolean enabled,
        @Min(0) @Max(100_000) Integer page,
        @Min(1) @Max(100) Integer size,
        @Pattern(regexp = "(title|price|createdAt)(,(asc|desc))?",
                message = "usa title, price o createdAt, seguido opcionalmente de ,asc o ,desc")
        String sort) {

    public Pageable pageable() {
        return new BookQuery(q, categoryId, page, size, sort).pageable();
    }
}
