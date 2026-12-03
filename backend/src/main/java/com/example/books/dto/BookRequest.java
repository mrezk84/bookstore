package com.example.books.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record BookRequest(
        @NotNull @Pattern(regexp = "[0-9]{13}", message = "debe tener 13 dígitos") String isbn,
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 150) String author,
        @Size(max = 5000) String description,
        @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal price,
        /* Obligatorio al crear; al editar no se acepta (el stock se ajusta con PATCH /admin/books/{id}/stock) */
        @Min(0) @Max(1_000_000) Integer stock,
        // Solo http(s): evita esquemas como javascript: en la portada
        @Size(max = 500) @Pattern(regexp = "https?://\\S+", message = "debe ser una URL http o https")
        String coverUrl,
        @NotNull Long categoryId,
        /* Opcional: al crear vale true; al editar conserva el valor actual */
        Boolean enabled) {
}
