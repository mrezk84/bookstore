package com.example.books.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** Parámetros de paginación de las listas sin otros filtros. */
public record PageQuery(@Min(0) @Max(100_000) Integer page, @Min(1) @Max(100) Integer size) {

    public Pageable pageable(int defaultSize, Sort sort) {
        return PageRequest.of(page == null ? 0 : page, size == null ? defaultSize : size, sort);
    }
}
