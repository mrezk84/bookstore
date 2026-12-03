package com.example.books;

import com.example.books.model.Book;
import com.example.books.model.Category;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Administración del backend: libros, stock, categorías y pedidos (RF-11 a RF-14). */
class AdminTests extends ShopTestSupport {

    private String admin;

    @BeforeEach
    void adminToken() throws Exception {
        admin = admin();
    }

    // --- RF-11 · Libros ---

    @Test
    void listingIncludesDisabledBooksAndFilters() throws Exception {
        book("Rayuela", "10.00", 5);
        Book hidden = book("Ficciones", "12.00", 2);
        hidden.setEnabled(false);
        books.save(hidden);
        Category history = categories.save(new Category(null, "Historia"));
        Book other = book("Sapiens", "20.00", 1);
        other.setCategory(history);
        books.save(other);

        send(HttpMethod.GET, "/api/v1/admin/books", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[?(@.title=='Ficciones')].enabled").value(false))
                .andExpect(jsonPath("$.content[?(@.title=='Ficciones')].stock").value(2));
        send(HttpMethod.GET, "/api/v1/admin/books?enabled=false", null)
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(hidden.getId()));
        send(HttpMethod.GET, "/api/v1/admin/books?enabled=true", null)
                .andExpect(jsonPath("$.totalElements").value(2));
        send(HttpMethod.GET, "/api/v1/admin/books?categoryId=" + history.getId(), null)
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(other.getId()));
        send(HttpMethod.GET, "/api/v1/admin/books?q=ficc", null)
                .andExpect(jsonPath("$.totalElements").value(1));
        // El catálogo público sigue mostrando solo los habilitados
        mvc.perform(get("/api/v1/books")).andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void invalidListParametersAreRejected() throws Exception {
        for (String query : new String[]{"size=101", "page=-1", "sort=stock", "enabled=quizas"}) {
            send(HttpMethod.GET, "/api/v1/admin/books?" + query, null)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
    }

    @Test
    void adminSeesADisabledBookThatTheCatalogHides() throws Exception {
        Book hidden = book("Ficciones", "12.00", 2);
        hidden.setEnabled(false);
        books.save(hidden);

        send(HttpMethod.GET, "/api/v1/admin/books/" + hidden.getId(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));
        mvc.perform(get("/api/v1/books/" + hidden.getId())).andExpect(status().isNotFound());
        send(HttpMethod.GET, "/api/v1/admin/books/987654", null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void deleteDisablesTheBookInsteadOfRemovingIt() throws Exception {
        Book book = book("Rayuela", "10.00", 5);

        send(HttpMethod.DELETE, "/api/v1/admin/books/" + book.getId(), null).andExpect(status().isNoContent());
        // Es idempotente
        send(HttpMethod.DELETE, "/api/v1/admin/books/" + book.getId(), null).andExpect(status().isNoContent());

        assertThat(books.findById(book.getId())).get().extracting(Book::isEnabled).isEqualTo(false);
        mvc.perform(get("/api/v1/books/" + book.getId())).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/books")).andExpect(jsonPath("$.totalElements").value(0));
        send(HttpMethod.DELETE, "/api/v1/admin/books/987654", null).andExpect(status().isNotFound());
    }

    @Test
    void aBookWithOrdersCanBeDisabledAndKeepsTheHistory() throws Exception {
        Book book = book("Rayuela", "10.00", 5);
        String auth = customer();
        addToCart(auth, book, 1).andExpect(status().isOk());
        long orderId = id(checkout(auth, "10.00").andExpect(status().isCreated()));

        send(HttpMethod.DELETE, "/api/v1/admin/books/" + book.getId(), null).andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/orders/" + orderId).header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("Rayuela"));
    }

    @Test
    void aDisabledBookCanBeEnabledAgain() throws Exception {
        Book book = book("Rayuela", "10.00", 5);
        send(HttpMethod.DELETE, "/api/v1/admin/books/" + book.getId(), null).andExpect(status().isNoContent());

        send(HttpMethod.PUT, "/api/v1/admin/books/" + book.getId(),
                bookJson(book.getIsbn(), null, ",\"enabled\":true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.stock").value(5));
        mvc.perform(get("/api/v1/books/" + book.getId())).andExpect(status().isOk());
    }

    @Test
    void stockIsOnlyAcceptedWhenCreating() throws Exception {
        send(HttpMethod.POST, "/api/v1/admin/books", bookJson("9780000000099", null, ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("stock"));

        String created = send(HttpMethod.POST, "/api/v1/admin/books", bookJson("9780000000099", 5, ""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stock").value(5))
                .andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(created, "$.id");

        send(HttpMethod.PUT, "/api/v1/admin/books/" + id, bookJson("9780000000099", 99, ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("stock"));
        send(HttpMethod.PUT, "/api/v1/admin/books/" + id, bookJson("9780000000099", null, ",\"title\":\"Otro\""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stock").value(5));
        assertThat(books.findById(id.longValue()).orElseThrow().getStock()).isEqualTo(5);
    }

    @Test
    void duplicatedIsbnIsAConflictWhenEditingToo() throws Exception {
        Book first = book("Rayuela", "10.00", 5);
        Book second = book("Ficciones", "12.00", 2);

        send(HttpMethod.PUT, "/api/v1/admin/books/" + second.getId(), bookJson(first.getIsbn(), null, ""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ISBN_TAKEN"));
        // Conservar el propio ISBN no es un conflicto
        send(HttpMethod.PUT, "/api/v1/admin/books/" + second.getId(), bookJson(second.getIsbn(), null, ""))
                .andExpect(status().isOk());
    }

    // --- RF-13 · Stock ---

    @Test
    void stockIsAdjustedRelatively() throws Exception {
        Book book = book("Rayuela", "10.00", 5);

        patchStock(book.getId(), 3).andExpect(status().isOk()).andExpect(jsonPath("$.stock").value(8));
        patchStock(book.getId(), -8).andExpect(status().isOk())
                .andExpect(jsonPath("$.stock").value(0))
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.category.name").value("Novela"));
        assertThat(stockOf(book)).isZero();
    }

    @Test
    void stockCannotGoNegative() throws Exception {
        Book book = book("Rayuela", "10.00", 2);

        patchStock(book.getId(), -3)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"))
                .andExpect(jsonPath("$.bookId").value(book.getId()))
                .andExpect(jsonPath("$.availableStock").value(2));
        assertThat(stockOf(book)).isEqualTo(2);
    }

    @Test
    void stockAdjustmentValidatesTheRequest() throws Exception {
        Book book = book("Rayuela", "10.00", 2);

        patchStock(987654L, 1).andExpect(status().isNotFound());
        for (String body : new String[]{"{}", "{\"delta\":100001}", "{\"delta\":-100001}", "{\"delta\":\"x\"}"}) {
            send(HttpMethod.PATCH, "/api/v1/admin/books/" + book.getId() + "/stock", body)
                    .andExpect(status().isBadRequest());
        }
        assertThat(stockOf(book)).isEqualTo(2);
    }

    @Test
    void stockOfADisabledBookCanBeAdjusted() throws Exception {
        Book book = book("Rayuela", "10.00", 2);
        send(HttpMethod.DELETE, "/api/v1/admin/books/" + book.getId(), null).andExpect(status().isNoContent());

        patchStock(book.getId(), 4).andExpect(status().isOk()).andExpect(jsonPath("$.stock").value(6));
    }

    @Test
    void simultaneousAdjustmentsNeverLeaveNegativeStock() throws Exception {
        Book book = book("Rayuela", "10.00", 10);

        List<Callable<Integer>> tasks = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            tasks.add(() -> patchStock(book.getId(), -3).andReturn().getResponse().getStatus());
        }
        List<Integer> statuses = runTogether(tasks);

        assertThat(statuses).filteredOn(code -> code == 200).hasSize(3);
        assertThat(statuses).filteredOn(code -> code == 409).hasSize(3);
        assertThat(stockOf(book)).isEqualTo(1);
    }

    // --- RF-12 · Categorías ---

    @Test
    void aCategoryWithBooksCannotBeDeleted() throws Exception {
        book("Rayuela", "10.00", 5);

        send(HttpMethod.DELETE, "/api/v1/admin/categories/" + category.getId(), null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATEGORY_IN_USE"));
        assertThat(categories.existsById(category.getId())).isTrue();
    }

    @Test
    void aDisabledBookStillHoldsItsCategory() throws Exception {
        Book book = book("Rayuela", "10.00", 5);
        send(HttpMethod.DELETE, "/api/v1/admin/books/" + book.getId(), null).andExpect(status().isNoContent());

        send(HttpMethod.DELETE, "/api/v1/admin/categories/" + category.getId(), null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATEGORY_IN_USE"));
    }

    @Test
    void anEmptyCategoryCanBeCreatedRenamedAndDeleted() throws Exception {
        String created = send(HttpMethod.POST, "/api/v1/admin/categories", "{\"name\":\"  Poesía \"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Poesía"))
                .andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(created, "$.id");

        send(HttpMethod.PUT, "/api/v1/admin/categories/" + id, "{\"name\":\"Poemas\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Poemas"));
        send(HttpMethod.DELETE, "/api/v1/admin/categories/" + id, null).andExpect(status().isNoContent());
        assertThat(categories.existsById(id.longValue())).isFalse();
    }

    @Test
    void renamingToAnExistingNameIsAConflictButChangingCaseIsNot() throws Exception {
        Category other = categories.save(new Category(null, "Ensayo"));

        send(HttpMethod.PUT, "/api/v1/admin/categories/" + other.getId(), "{\"name\":\"NOVELA\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATEGORY_NAME_TAKEN"));
        send(HttpMethod.PUT, "/api/v1/admin/categories/" + other.getId(), "{\"name\":\"ENSAYO\"}")
                .andExpect(status().isOk());
    }

    @Test
    void invalidCategoryNamesAreRejected() throws Exception {
        for (String body : new String[]{"{}", "{\"name\":\"   \"}", "{\"name\":\"" + "x".repeat(51) + "\"}"}) {
            send(HttpMethod.POST, "/api/v1/admin/categories", body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
    }

    // --- RF-14 · Pedidos ---

    @Test
    void adminListsEveryCustomersOrdersAndFiltersByStatus() throws Exception {
        long first = pendingOrder(customer());
        long second = pendingOrder(customer());
        send(HttpMethod.PATCH, "/api/v1/admin/orders/" + second + "/status", "{\"status\":\"PAID\"}")
                .andExpect(status().isOk());

        send(HttpMethod.GET, "/api/v1/admin/orders", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(second))
                .andExpect(jsonPath("$.content[0].customerEmail").value(emailOf(second)))
                .andExpect(jsonPath("$.content[1].id").value(first));
        send(HttpMethod.GET, "/api/v1/admin/orders?status=PENDING", null)
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(first));
        send(HttpMethod.GET, "/api/v1/admin/orders?status=SHIPPED", null)
                .andExpect(jsonPath("$.totalElements").value(0));
        for (String query : new String[]{"status=NADA", "size=101", "page=-1"}) {
            send(HttpMethod.GET, "/api/v1/admin/orders?" + query, null)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
    }

    @Test
    void adminSeesTheDetailOfAnyOrderButCustomersDoNotSeeEmails() throws Exception {
        String auth = customer();
        long orderId = pendingOrder(auth);

        send(HttpMethod.GET, "/api/v1/admin/orders/" + orderId, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerEmail").value(emailOf(orderId)))
                .andExpect(jsonPath("$.shippingName").value("Ana Pérez"))
                .andExpect(jsonPath("$.items[0].title").value("Libro"));
        send(HttpMethod.GET, "/api/v1/admin/orders/987654", null).andExpect(status().isNotFound());

        mvc.perform(get("/api/v1/orders/" + orderId).header("Authorization", auth))
                .andExpect(jsonPath("$.customerEmail").doesNotExist());
        mvc.perform(get("/api/v1/orders").header("Authorization", auth))
                .andExpect(jsonPath("$.content[0].customerEmail").doesNotExist());
    }

    @Test
    void anOrderFollowsItsLifecycle() throws Exception {
        long orderId = pendingOrder(customer());

        for (String next : new String[]{"PAID", "SHIPPED", "DELIVERED"}) {
            send(HttpMethod.PATCH, "/api/v1/admin/orders/" + orderId + "/status", "{\"status\":\"" + next + "\"}")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(next))
                    .andExpect(jsonPath("$.customerEmail").value(emailOf(orderId)));
        }
    }

    @Test
    void invalidTransitionsAreConflicts() throws Exception {
        long orderId = pendingOrder(customer());

        // PENDING no puede enviarse sin pagar
        send(HttpMethod.PATCH, "/api/v1/admin/orders/" + orderId + "/status", "{\"status\":\"SHIPPED\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"))
                .andExpect(jsonPath("$.currentStatus").value("PENDING"));
        for (String next : new String[]{"PAID", "SHIPPED", "DELIVERED"}) {
            send(HttpMethod.PATCH, "/api/v1/admin/orders/" + orderId + "/status", "{\"status\":\"" + next + "\"}")
                    .andExpect(status().isOk());
        }
        // DELIVERED es final
        for (String next : new String[]{"PENDING", "CANCELLED", "DELIVERED"}) {
            send(HttpMethod.PATCH, "/api/v1/admin/orders/" + orderId + "/status", "{\"status\":\"" + next + "\"}")
                    .andExpect(status().isConflict());
        }
    }

    @Test
    void statusRequestsAreValidated() throws Exception {
        long orderId = pendingOrder(customer());

        for (String body : new String[]{"{}", "{\"status\":\"NADA\"}", "{\"status\":null}"}) {
            send(HttpMethod.PATCH, "/api/v1/admin/orders/" + orderId + "/status", body)
                    .andExpect(status().isBadRequest());
        }
        send(HttpMethod.PATCH, "/api/v1/admin/orders/987654/status", "{\"status\":\"PAID\"}")
                .andExpect(status().isNotFound());
    }

    @Test
    void cancellingAPaidOrderRestoresTheStockExactlyOnce() throws Exception {
        Book book = book("Libro", "10.00", 5);
        String auth = customer();
        addToCart(auth, book, 2);
        long orderId = id(checkout(auth, "20.00").andExpect(status().isCreated()));
        send(HttpMethod.PATCH, "/api/v1/admin/orders/" + orderId + "/status", "{\"status\":\"PAID\"}")
                .andExpect(status().isOk());
        assertThat(stockOf(book)).isEqualTo(3);

        send(HttpMethod.PATCH, "/api/v1/admin/orders/" + orderId + "/status", "{\"status\":\"CANCELLED\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(stockOf(book)).isEqualTo(5);

        send(HttpMethod.PATCH, "/api/v1/admin/orders/" + orderId + "/status", "{\"status\":\"CANCELLED\"}")
                .andExpect(status().isConflict());
        assertThat(stockOf(book)).isEqualTo(5);
    }

    @Test
    void simultaneousAdminCancellationsRestoreTheStockOnce() throws Exception {
        Book book = book("Libro", "10.00", 5);
        String auth = customer();
        addToCart(auth, book, 2);
        long orderId = id(checkout(auth, "20.00").andExpect(status().isCreated()));

        List<Integer> statuses = runTogether(List.of(
                () -> send(HttpMethod.PATCH, "/api/v1/admin/orders/" + orderId + "/status",
                        "{\"status\":\"CANCELLED\"}").andReturn().getResponse().getStatus(),
                () -> send(HttpMethod.PATCH, "/api/v1/admin/orders/" + orderId + "/status",
                        "{\"status\":\"CANCELLED\"}").andReturn().getResponse().getStatus()));

        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        assertThat(stockOf(book)).isEqualTo(5);
    }

    @Test
    void aCustomerCancellationAndAnAdminCancellationRestoreOnce() throws Exception {
        Book book = book("Libro", "10.00", 5);
        String auth = customer();
        addToCart(auth, book, 2);
        long orderId = id(checkout(auth, "20.00").andExpect(status().isCreated()));

        List<Integer> statuses = runTogether(List.of(
                () -> mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                                .post("/api/v1/orders/" + orderId + "/cancel").header("Authorization", auth))
                        .andReturn().getResponse().getStatus(),
                () -> send(HttpMethod.PATCH, "/api/v1/admin/orders/" + orderId + "/status",
                        "{\"status\":\"CANCELLED\"}").andReturn().getResponse().getStatus()));

        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        assertThat(stockOf(book)).isEqualTo(5);
    }

    // --- Ayudas ---

    private ResultActions send(HttpMethod method, String url, String body) throws Exception {
        var builder = request(method, url).header("Authorization", admin);
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(builder);
    }

    private ResultActions patchStock(Long bookId, int delta) throws Exception {
        return send(HttpMethod.PATCH, "/api/v1/admin/books/" + bookId + "/stock", "{\"delta\":" + delta + "}");
    }

    /** Cuerpo de libro; {@code stock} nulo lo omite y {@code extra} se agrega al final (puede repetir campos). */
    private String bookJson(String isbn, Integer stock, String extra) {
        String title = extra.contains("\"title\"") ? "" : ",\"title\":\"Título\"";
        return "{\"isbn\":\"%s\"%s,\"author\":\"Autor\",\"price\":15.50%s,\"categoryId\":%d%s}".formatted(
                isbn, title, stock == null ? "" : ",\"stock\":" + stock, category.getId(), extra);
    }

    private long pendingOrder(String auth) throws Exception {
        Book book = book("Libro", "10.00", 5);
        addToCart(auth, book, 1).andExpect(status().isOk());
        return id(checkout(auth, "10.00").andExpect(status().isCreated()));
    }

    private String emailOf(long orderId) {
        return jdbc.queryForObject(
                "select u.email from orders o join users u on u.id = o.user_id where o.id = ?", String.class, orderId);
    }

    private static long id(ResultActions result) throws Exception {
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
