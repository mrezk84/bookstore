package com.example.books.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CheckoutRequest(
        @NotBlank @Size(max = 100) String shippingName,
        @NotBlank @Size(max = 300) String shippingAddress,
        /* Total que el cliente está viendo; si cambió, el pedido se rechaza */
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal expectedTotal) {
}
