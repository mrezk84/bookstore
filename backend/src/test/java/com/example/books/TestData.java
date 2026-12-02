package com.example.books;

import org.springframework.jdbc.core.JdbcTemplate;

/** Limpieza compartida: carritos y pedidos apuntan a libros, así que deben borrarse antes que ellos. */
final class TestData {

    private TestData() {
    }

    static void clearSales(JdbcTemplate jdbc) {
        jdbc.execute("delete from order_items");
        jdbc.execute("delete from orders");
        jdbc.execute("delete from cart_items");
        jdbc.execute("delete from carts");
    }
}
