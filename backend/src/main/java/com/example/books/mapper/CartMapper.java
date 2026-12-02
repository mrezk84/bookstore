package com.example.books.mapper;

import com.example.books.dto.CartItemResponse;
import com.example.books.dto.CartResponse;
import com.example.books.model.Book;
import com.example.books.model.CartItem;

import java.math.BigDecimal;
import java.util.List;

public final class CartMapper {

    private CartMapper() {
    }

    public static CartResponse toResponse(List<CartItem> items) {
        List<CartItemResponse> lines = items.stream().map(CartMapper::toItem).toList();
        BigDecimal total = lines.stream().map(CartItemResponse::subtotal)
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        return new CartResponse(lines, total);
    }

    private static CartItemResponse toItem(CartItem item) {
        Book book = item.getBook();
        return new CartItemResponse(book.getId(), book.getTitle(), book.getPrice(), item.getQuantity(),
                book.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())),
                book.getStock(), book.isEnabled() && book.getStock() >= item.getQuantity());
    }
}
