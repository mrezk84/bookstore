package com.example.books;

import com.example.books.chat.ChatToolExecutor;
import com.example.books.model.Book;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ChatToolTests extends ShopTestSupport {

    @Autowired ChatToolExecutor tools;

    private String ok(Long userId, String name, Map<String, Object> input) {
        var result = tools.execute(userId, name, input);
        assertThat(result.error()).as(result.content()).isFalse();
        return result.content();
    }

    private void assertError(Long userId, String name, Map<String, Object> input, String prefix) {
        var result = tools.execute(userId, name, input);
        assertThat(result.error()).isTrue();
        assertThat(result.content()).startsWith(prefix);
    }

    /** Registra un cliente, compra un libro y devuelve [userId, orderId]. */
    private long[] buyer(Book book) throws Exception {
        String auth = customer();
        addToCart(auth, book, 1);
        String order = checkout(auth, book.getPrice().toString()).andReturn().getResponse().getContentAsString();
        long orderId = ((Number) JsonPath.read(order, "$.id")).longValue();
        long userId = jdbc.queryForObject("select user_id from orders where id = ?", Long.class, orderId);
        return new long[] {userId, orderId};
    }

    @Test
    void searchFiltersByTextAndPriceAndHidesDisabledBooksAndStock() {
        book("Mar azul", "10.00", 3);
        book("Mar rojo", "30.00", 0);
        Book hidden = book("Mar oculto", "5.00", 1);
        hidden.setEnabled(false);
        books.save(hidden);

        String all = ok(null, "search_books", Map.of("query", "mar"));
        assertThat(JsonPath.<List<String>>read(all, "$[*].title")).containsExactly("Mar azul", "Mar rojo");
        assertThat(all).doesNotContain("stock", "isbn");

        String cheap = ok(null, "search_books", Map.of("maxPrice", 20, "limit", 10));
        assertThat(JsonPath.<List<String>>read(cheap, "$[*].title")).containsExactly("Mar azul");

        assertError(null, "get_book", Map.of("bookId", hidden.getId()), "NOT_FOUND");
        assertThat(ok(null, "list_categories", Map.of())).contains("Novela");
    }

    @Test
    void validatesEveryInput() {
        assertError(1L, "search_books", Map.of("limit", 11), "INVALID_INPUT");
        assertError(1L, "search_books", Map.of("limit", 1.5), "INVALID_INPUT");
        assertError(1L, "search_books", Map.of("maxPrice", -1), "INVALID_INPUT");
        assertError(1L, "search_books", Map.of("maxPrice", "10"), "INVALID_INPUT");
        assertError(1L, "search_books", Map.of("query", "a".repeat(101)), "INVALID_INPUT");
        assertError(1L, "get_book", Map.of(), "INVALID_INPUT");
        assertError(1L, "get_my_order", Map.of("orderId", "1 or 1=1"), "INVALID_INPUT");
        assertError(1L, "list_my_orders", Map.of("userId", 2), "INVALID_INPUT");
        assertError(1L, "cancel_order", Map.of(), "INVALID_INPUT");
    }

    @Test
    void anonymousConversationsCannotReadOrders() {
        assertError(null, "list_my_orders", Map.of(), "LOGIN_REQUIRED");
        assertError(null, "get_my_order", Map.of("orderId", 1), "LOGIN_REQUIRED");
    }

    @Test
    void customersOnlySeeTheirOwnOrdersWithoutPersonalData() throws Exception {
        Book book = book("Uno", "10.00", 5);
        long[] ana = buyer(book);
        long[] other = buyer(book);

        String list = ok(ana[0], "list_my_orders", Map.of());
        assertThat(JsonPath.<List<Integer>>read(list, "$[*].id")).containsExactly((int) ana[1]);

        String order = ok(ana[0], "get_my_order", Map.of("orderId", ana[1]));
        assertThat(order).contains("Uno", "PENDING")
                .doesNotContain("Calle 123", "Ana", "@example.com", "shipping", "Email");

        // Un pedido ajeno responde igual que uno inexistente
        assertThat(tools.execute(ana[0], "get_my_order", Map.of("orderId", other[1])))
                .isEqualTo(tools.execute(ana[0], "get_my_order", Map.of("orderId", 999_999)));
    }
}
