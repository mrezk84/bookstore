package com.example.books;

import com.example.books.model.Book;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OrderTests extends ShopTestSupport {

    // --- Checkout ---

    @Test
    void checkoutCreatesTheOrderDeductsStockAndEmptiesTheCart() throws Exception {
        Book first = book("Uno", "15.50", 10);
        Book second = book("Dos", "4.00", 3);
        String auth = customer();
        addToCart(auth, first, 2);
        addToCart(auth, second, 3);

        checkout(auth, "43.00")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.total").value(43.0))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].title").value("Uno"))
                .andExpect(jsonPath("$.items[0].subtotal").value(31.0));

        assertThat(stockOf(first)).isEqualTo(8);
        assertThat(stockOf(second)).isZero();
        getCart(auth).andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void orderLinesKeepThePriceAndTitleOfTheMomentOfPurchase() throws Exception {
        Book book = book("Título original", "10.00", 5);
        String auth = customer();
        addToCart(auth, book, 2);
        long orderId = id(checkout(auth, "20.00").andExpect(status().isCreated()));

        book.setTitle("Título nuevo");
        book.setPrice(new BigDecimal("99.00"));
        books.save(book);

        mvc.perform(get("/api/v1/orders/" + orderId).header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("Título original"))
                .andExpect(jsonPath("$.items[0].unitPrice").value(10.0))
                .andExpect(jsonPath("$.total").value(20.0));
    }

    @Test
    void emptyCartCannotBeCheckedOut() throws Exception {
        checkout(customer(), "0.00")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMPTY_CART"));
        assertThat(orderCount()).isZero();
    }

    @Test
    void changedTotalIsRejectedAndNothingChanges() throws Exception {
        Book book = book("Libro", "10.00", 5);
        String auth = customer();
        addToCart(auth, book, 2);
        book.setPrice(new BigDecimal("11.00"));
        books.save(book);

        checkout(auth, "20.00")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TOTAL_CHANGED"))
                .andExpect(jsonPath("$.currentTotal").value(22.0));

        assertThat(orderCount()).isZero();
        assertThat(stockOf(book)).isEqualTo(5);
        getCart(auth).andExpect(jsonPath("$.items", hasSize(1)));
    }

    @Test
    void disabledBookBlocksTheCheckout() throws Exception {
        Book book = book("Libro", "10.00", 5);
        String auth = customer();
        addToCart(auth, book, 1);
        book.setEnabled(false);
        books.save(book);

        checkout(auth, "10.00")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BOOK_UNAVAILABLE"))
                .andExpect(jsonPath("$.bookId").value(book.getId()));
        assertThat(orderCount()).isZero();
    }

    @Test
    void lackOfStockRollsBackEverythingAndNamesTheBook() throws Exception {
        Book plenty = book("Con stock", "10.00", 5);
        Book scarce = book("Sin stock", "10.00", 5);
        String auth = customer();
        addToCart(auth, plenty, 1);
        addToCart(auth, scarce, 3);
        scarce.setStock(2); // otra compra se llevó unidades
        books.save(scarce);

        checkout(auth, "40.00")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"))
                .andExpect(jsonPath("$.bookId").value(scarce.getId()))
                .andExpect(jsonPath("$.availableStock").value(2));

        assertThat(orderCount()).isZero();
        assertThat(stockOf(plenty)).isEqualTo(5); // el descuento anterior se revirtió
        assertThat(stockOf(scarce)).isEqualTo(2);
        getCart(auth).andExpect(jsonPath("$.items", hasSize(2)));
    }

    @Test
    void invalidShippingDataIsRejected() throws Exception {
        Book book = book("Libro", "10.00", 5);
        String auth = customer();
        addToCart(auth, book, 1);
        mvc.perform(post("/api/v1/orders").header("Authorization", auth).contentType("application/json")
                        .content("{\"shippingName\":\" \",\"shippingAddress\":\"x\",\"expectedTotal\":10.00}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mvc.perform(post("/api/v1/orders").header("Authorization", auth).contentType("application/json")
                        .content("{\"shippingName\":\"Ana\",\"shippingAddress\":\"x\"}"))
                .andExpect(status().isBadRequest());
        assertThat(orderCount()).isZero();
    }

    // --- Concurrencia ---

    @Test
    void onlyOneOfSeveralSimultaneousBuyersGetsTheLastUnit() throws Exception {
        Book lastUnit = book("Última unidad", "10.00", 1);
        int buyers = 6;
        List<String> auths = new ArrayList<>();
        for (int i = 0; i < buyers; i++) {
            String auth = customer();
            addToCart(auth, lastUnit, 1).andExpect(status().isOk());
            auths.add(auth);
        }

        List<Integer> statuses = runTogether(auths.stream()
                .<Callable<Integer>>map(auth -> () -> checkout(auth, "10.00").andReturn().getResponse().getStatus())
                .toList());

        assertThat(statuses).filteredOn(code -> code == 201).hasSize(1);
        assertThat(statuses).filteredOn(code -> code == 409).hasSize(buyers - 1);
        assertThat(stockOf(lastUnit)).isZero();
        assertThat(orderCount()).isEqualTo(1);
    }

    @Test
    void simultaneousBuyersOfTwoBooksNeverOversellNorDeadlock() throws Exception {
        Book a = book("A", "10.00", 3);
        Book b = book("B", "10.00", 3);
        List<String> auths = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            String auth = customer();
            // Mitad compra A y B; la otra mitad, B y A (distinto orden de inserción)
            if (i % 2 == 0) {
                addToCart(auth, a, 1);
                addToCart(auth, b, 1);
            } else {
                addToCart(auth, b, 1);
                addToCart(auth, a, 1);
            }
            auths.add(auth);
        }

        List<Integer> statuses = runTogether(auths.stream()
                .<Callable<Integer>>map(auth -> () -> checkout(auth, "20.00").andReturn().getResponse().getStatus())
                .toList());

        assertThat(statuses).filteredOn(code -> code == 201).hasSize(3);
        assertThat(statuses).filteredOn(code -> code == 409).hasSize(3);
        assertThat(stockOf(a)).isZero();
        assertThat(stockOf(b)).isZero();
        assertThat(orderCount()).isEqualTo(3);
    }

    @Test
    void doubleSubmitCreatesASingleOrder() throws Exception {
        Book book = book("Libro", "10.00", 10);
        String auth = customer();
        addToCart(auth, book, 2);

        List<Integer> statuses = runTogether(List.of(
                () -> checkout(auth, "20.00").andReturn().getResponse().getStatus(),
                () -> checkout(auth, "20.00").andReturn().getResponse().getStatus()));

        assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        assertThat(orderCount()).isEqualTo(1);
        assertThat(stockOf(book)).isEqualTo(8);
    }

    // --- Pago ---

    @Test
    void customerCanPayAPendingOrderOnlyOnce() throws Exception {
        String auth = customer();
        long orderId = pendingOrder(auth);

        mvc.perform(post("/api/v1/orders/" + orderId + "/pay").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));
        mvc.perform(post("/api/v1/orders/" + orderId + "/pay").header("Authorization", auth))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));
    }

    // --- Cancelación ---

    @Test
    void cancellingRestoresTheStockExactlyOnce() throws Exception {
        Book book = book("Libro", "10.00", 5);
        String auth = customer();
        addToCart(auth, book, 2);
        long orderId = id(checkout(auth, "20.00").andExpect(status().isCreated()));
        assertThat(stockOf(book)).isEqualTo(3);

        mvc.perform(post("/api/v1/orders/" + orderId + "/cancel").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(stockOf(book)).isEqualTo(5);

        mvc.perform(post("/api/v1/orders/" + orderId + "/cancel").header("Authorization", auth))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));
        assertThat(stockOf(book)).isEqualTo(5);
    }

    @Test
    void simultaneousCancellationsRestoreTheStockOnce() throws Exception {
        Book book = book("Libro", "10.00", 5);
        String auth = customer();
        addToCart(auth, book, 2);
        long orderId = id(checkout(auth, "20.00").andExpect(status().isCreated()));

        List<Integer> statuses = runTogether(List.of(
                () -> mvc.perform(post("/api/v1/orders/" + orderId + "/cancel").header("Authorization", auth))
                        .andReturn().getResponse().getStatus(),
                () -> mvc.perform(post("/api/v1/orders/" + orderId + "/cancel").header("Authorization", auth))
                        .andReturn().getResponse().getStatus()));

        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        assertThat(stockOf(book)).isEqualTo(5);
    }

    @Test
    void paidOrdersCannotBeCancelledByTheCustomer() throws Exception {
        Book book = book("Libro", "10.00", 5);
        String auth = customer();
        addToCart(auth, book, 1);
        long orderId = id(checkout(auth, "10.00").andExpect(status().isCreated()));
        mvc.perform(post("/api/v1/orders/" + orderId + "/pay").header("Authorization", auth))
                .andExpect(status().isOk());

        mvc.perform(post("/api/v1/orders/" + orderId + "/cancel").header("Authorization", auth))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));
        assertThat(stockOf(book)).isEqualTo(4);
    }

    // --- Historial y propiedad ---

    @Test
    void historyListsOnlyMyOrdersNewestFirst() throws Exception {
        String ana = customer();
        String luis = customer();
        long first = pendingOrder(ana);
        long second = pendingOrder(ana);
        pendingOrder(luis);

        mvc.perform(get("/api/v1/orders").header("Authorization", ana))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.content[0].id").value(second))
                .andExpect(jsonPath("$.content[1].id").value(first))
                .andExpect(jsonPath("$.content[0].status").value("PENDING"));
    }

    @Test
    void anotherCustomersOrderLooksNonexistent() throws Exception {
        long orderId = pendingOrder(customer());
        String intruder = customer();

        mvc.perform(get("/api/v1/orders/" + orderId).header("Authorization", intruder))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/orders/" + orderId + "/pay").header("Authorization", intruder))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/orders/" + orderId + "/cancel").header("Authorization", intruder))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/orders/999999").header("Authorization", intruder))
                .andExpect(status().isNotFound());
    }

    @Test
    void onlyCustomersCanUseOrders() throws Exception {
        mvc.perform(get("/api/v1/orders")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/orders").header("Authorization", admin())).andExpect(status().isForbidden());
        checkout(admin(), "10.00").andExpect(status().isForbidden());
    }

    @Test
    void pageSizeIsLimited() throws Exception {
        mvc.perform(get("/api/v1/orders?size=101").header("Authorization", customer()))
                .andExpect(status().isBadRequest());
    }

    // --- Ayudas ---

    private long pendingOrder(String auth) throws Exception {
        Book book = book("Libro " + System.nanoTime(), "10.00", 5);
        addToCart(auth, book, 1).andExpect(status().isOk());
        return id(checkout(auth, "10.00").andExpect(status().isCreated()));
    }

    private static long id(org.springframework.test.web.servlet.ResultActions result) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    /** Lanza las tareas a la vez (con una barrera) y devuelve sus resultados. */
    private static <T> List<T> runTogether(List<Callable<T>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        try {
            CyclicBarrier start = new CyclicBarrier(tasks.size());
            List<Future<T>> futures = tasks.stream()
                    .map(task -> pool.submit(() -> {
                        start.await();
                        return task.call();
                    }))
                    .toList();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get());
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }
}
