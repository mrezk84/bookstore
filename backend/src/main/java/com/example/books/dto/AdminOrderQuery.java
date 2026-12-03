package com.example.books.dto;

import com.example.books.model.OrderStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Parámetros de listado de pedidos del administrador. Todos son opcionales. */
public record AdminOrderQuery(
        OrderStatus status,
        @Min(0) @Max(100_000) Integer page,
        @Min(1) @Max(100) Integer size) {

    public PageQuery pageQuery() {
        return new PageQuery(page, size);
    }
}
