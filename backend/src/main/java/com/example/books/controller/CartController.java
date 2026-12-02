package com.example.books.controller;

import com.example.books.dto.AddCartItemRequest;
import com.example.books.dto.CartResponse;
import com.example.books.dto.UpdateCartItemRequest;
import com.example.books.security.CurrentUser;
import com.example.books.service.CartService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Carrito del cliente autenticado. */
@RestController
@RequestMapping("/api/v1/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService service;

    @GetMapping
    public CartResponse get(@AuthenticationPrincipal Jwt jwt) {
        return service.get(CurrentUser.id(jwt));
    }

    @PostMapping("/items")
    public CartResponse add(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AddCartItemRequest request) {
        return service.add(CurrentUser.id(jwt), request);
    }

    @PutMapping("/items/{bookId}")
    public CartResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable("bookId") Long bookId,
                               @Valid @RequestBody UpdateCartItemRequest request) {
        return service.update(CurrentUser.id(jwt), bookId, request);
    }

    @DeleteMapping("/items/{bookId}")
    public CartResponse remove(@AuthenticationPrincipal Jwt jwt, @PathVariable("bookId") Long bookId) {
        return service.remove(CurrentUser.id(jwt), bookId);
    }
}
