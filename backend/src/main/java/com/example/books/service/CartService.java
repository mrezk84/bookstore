package com.example.books.service;

import com.example.books.dto.AddCartItemRequest;
import com.example.books.dto.CartResponse;
import com.example.books.dto.UpdateCartItemRequest;

public interface CartService {

    CartResponse get(Long userId);

    CartResponse add(Long userId, AddCartItemRequest request);

    CartResponse update(Long userId, Long bookId, UpdateCartItemRequest request);

    CartResponse remove(Long userId, Long bookId);
}
