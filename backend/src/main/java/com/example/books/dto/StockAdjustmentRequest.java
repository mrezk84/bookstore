package com.example.books.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Ajuste relativo: positivo repone, negativo descuenta. */
public record StockAdjustmentRequest(@NotNull @Min(-100_000) @Max(100_000) Integer delta) {
}
