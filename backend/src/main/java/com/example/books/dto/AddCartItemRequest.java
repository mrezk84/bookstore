package com.example.books.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AddCartItemRequest(@NotNull Long bookId, @NotNull @Positive Integer quantity) {
}
