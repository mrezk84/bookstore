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
        return new OrderSummaryResponse(order.getId(), order.getStatus(), order.getTotal(), order.getCreatedAt(), null);
    }

    public static OrderSummaryResponse toAdminSummary(Order order) {
        return new OrderSummaryResponse(order.getId(), order.getStatus(), order.getTotal(), order.getCreatedAt(),
                order.getUser().getEmail());
    }

    public static OrderResponse toResponse(Order order) {
        return build(order, null);
    }

    public static OrderResponse toAdminResponse(Order order) {
        return build(order, order.getUser().getEmail());
    }

    private static OrderResponse build(Order order, String customerEmail) {
        return new OrderResponse(order.getId(), order.getStatus(), order.getTotal(), order.getCreatedAt(),
                customerEmail, order.getShippingName(), order.getShippingAddress(),
                order.getItems().stream().map(OrderMapper::toItem).toList());
    }

    private static OrderItemResponse toItem(OrderItem item) {
        return new OrderItemResponse(item.getBookId(), item.getTitle(), item.getUnitPrice(), item.getQuantity(),
                item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
    }
}
