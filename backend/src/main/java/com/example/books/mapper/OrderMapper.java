package com.example.books.mapper;

import com.example.books.dto.OrderItemResponse;
import com.example.books.dto.OrderResponse;
import com.example.books.dto.OrderSummaryResponse;
import com.example.books.model.Order;
import com.example.books.model.OrderItem;

import java.math.BigDecimal;

public final class OrderMapper {

    private OrderMapper() {
    }

    public static OrderSummaryResponse toSummary(Order order) {
        return new OrderSummaryResponse(order.getId(), order.getStatus(), order.getTotal(), order.getCreatedAt());
    }

    public static OrderResponse toResponse(Order order) {
        return new OrderResponse(order.getId(), order.getStatus(), order.getTotal(), order.getCreatedAt(),
                order.getShippingName(), order.getShippingAddress(),
                order.getItems().stream().map(OrderMapper::toItem).toList());
    }

    private static OrderItemResponse toItem(OrderItem item) {
        return new OrderItemResponse(item.getBookId(), item.getTitle(), item.getUnitPrice(), item.getQuantity(),
                item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
    }
}
