package com.example.books.controller;

import com.example.books.dto.AdminOrderQuery;
import com.example.books.dto.OrderResponse;
import com.example.books.dto.OrderStatusRequest;
import com.example.books.dto.OrderSummaryResponse;
import com.example.books.dto.PageResponse;
import com.example.books.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Gestión de pedidos de todos los clientes (solo ADMIN): RF-14. */
@RestController
@RequestMapping("/api/v1/admin/orders")
@RequiredArgsConstructor
public class AdminOrderController {

    private final OrderService service;

    @GetMapping
    public PageResponse<OrderSummaryResponse> list(@Valid AdminOrderQuery query) {
        return service.listAll(query);
    }

    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable("id") Long id) {
        return service.getAny(id);
    }

    @PatchMapping("/{id}/status")
    public OrderResponse updateStatus(@PathVariable("id") Long id, @Valid @RequestBody OrderStatusRequest request) {
        return service.updateStatus(id, request.status());
    }
}
