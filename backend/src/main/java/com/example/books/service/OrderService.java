package com.example.books.service;

import com.example.books.dto.CheckoutRequest;
import com.example.books.dto.OrderResponse;
import com.example.books.dto.OrderSummaryResponse;
import com.example.books.dto.PageQuery;
import com.example.books.dto.PageResponse;

public interface OrderService {

    OrderResponse checkout(Long userId, CheckoutRequest request);

    PageResponse<OrderSummaryResponse> list(Long userId, PageQuery query);

    OrderResponse get(Long userId, Long orderId);

    OrderResponse pay(Long userId, Long orderId);

    OrderResponse cancel(Long userId, Long orderId);
}
