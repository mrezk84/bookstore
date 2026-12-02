package com.example.books;

import com.example.books.model.OrderStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static com.example.books.model.OrderStatus.CANCELLED;
import static com.example.books.model.OrderStatus.DELIVERED;
import static com.example.books.model.OrderStatus.PAID;
import static com.example.books.model.OrderStatus.PENDING;
import static com.example.books.model.OrderStatus.SHIPPED;
import static org.assertj.core.api.Assertions.assertThat;

/** Reglas del ciclo de vida del pedido (docs/spec/03-modelo-de-datos.md). */
class OrderStatusTests {

    @ParameterizedTest
    @CsvSource({"PENDING,PAID", "PENDING,CANCELLED", "PAID,SHIPPED", "PAID,CANCELLED", "SHIPPED,DELIVERED"})
    void allowedTransitions(OrderStatus from, OrderStatus to) {
        assertThat(from.canTransitionTo(to)).isTrue();
    }

    @Test
    void everyOtherTransitionIsForbidden() {
        int allowed = 0;
        for (OrderStatus from : OrderStatus.values()) {
            for (OrderStatus to : OrderStatus.values()) {
                if (from.canTransitionTo(to)) {
                    allowed++;
                }
            }
        }
        assertThat(allowed).isEqualTo(5);
    }

    @Test
    void finalStatesAreTerminal() {
        for (OrderStatus to : OrderStatus.values()) {
            assertThat(DELIVERED.canTransitionTo(to)).isFalse();
            assertThat(CANCELLED.canTransitionTo(to)).isFalse();
        }
        assertThat(SHIPPED.canTransitionTo(CANCELLED)).isFalse();
        assertThat(PAID.canTransitionTo(PENDING)).isFalse();
        assertThat(PENDING.canTransitionTo(SHIPPED)).isFalse();
    }
}
