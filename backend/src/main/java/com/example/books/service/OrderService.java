package com.example.books.service;

import com.example.books.dto.AdminOrderQuery;
import com.example.books.dto.CheckoutRequest;
import com.example.books.dto.OrderResponse;
import com.example.books.dto.OrderSummaryResponse;
import com.example.books.dto.PageQuery;
import com.example.books.dto.PageResponse;
import com.example.books.model.OrderStatus;

public interface OrderService {

    OrderResponse checkout(Long userId, CheckoutRequest request);

    PageResponse<OrderSummaryResponse> list(Long userId, PageQuery query);

    OrderResponse get(Long userId, Long orderId);

    OrderResponse pay(Long userId, Long orderId);

    OrderResponse cancel(Long userId, Long orderId);

    // --- Administrador: todos los pedidos, sin filtrar por cliente ---

    /** Más recientes primero; {@code status} nulo no filtra. */
    PageResponse<OrderSummaryResponse> listAll(AdminOrderQuery query);

    OrderResponse getAny(Long orderId);

    /** Aplica el ciclo de vida del pedido; al cancelar repone el stock. */
    OrderResponse updateStatus(Long orderId, OrderStatus status);
}
