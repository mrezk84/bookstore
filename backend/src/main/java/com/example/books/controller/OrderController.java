package com.example.books.controller;

import com.example.books.dto.CheckoutRequest;
import com.example.books.dto.OrderResponse;
import com.example.books.dto.OrderSummaryResponse;
import com.example.books.dto.PageQuery;
import com.example.books.dto.PageResponse;
import com.example.books.security.CurrentUser;
import com.example.books.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Pedidos del cliente autenticado. */
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService service;

    @PostMapping
    public ResponseEntity<OrderResponse> checkout(@AuthenticationPrincipal Jwt jwt,
                                                  @Valid @RequestBody CheckoutRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.checkout(CurrentUser.id(jwt), request));
    }

    @GetMapping
    public PageResponse<OrderSummaryResponse> list(@AuthenticationPrincipal Jwt jwt, @Valid PageQuery query) {
        return service.list(CurrentUser.id(jwt), query);
    }

    @GetMapping("/{id}")
    public OrderResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") Long id) {
        return service.get(CurrentUser.id(jwt), id);
    }

    @PostMapping("/{id}/pay")
    public OrderResponse pay(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") Long id) {
        return service.pay(CurrentUser.id(jwt), id);
    }

    @PostMapping("/{id}/cancel")
    public OrderResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") Long id) {
        return service.cancel(CurrentUser.id(jwt), id);
    }
}
