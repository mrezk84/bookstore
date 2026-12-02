package com.example.books;

import com.example.books.model.Book;
import com.example.books.model.Category;
import com.example.books.repository.BookRepo;
import com.example.books.repository.CategoryRepo;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Base de las pruebas de carrito y pedidos: datos limpios, clientes con token y llamadas frecuentes. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestDatabaseConfiguration.class)
abstract class ShopTestSupport {

    @Autowired protected MockMvc mvc;
    @Autowired protected BookRepo books;
    @Autowired protected CategoryRepo categories;
    @Autowired protected JdbcTemplate jdbc;

    protected Category category;
    private int isbnCounter;

    @BeforeEach
    void cleanData() {
        TestData.clearSales(jdbc);
        books.deleteAll();
        categories.deleteAll();
        category = categories.save(new Category(null, "Novela"));
    }

    protected Book book(String title, String price, int stock) {
        Book book = new Book();
        book.setIsbn("97800000%05d".formatted(++isbnCounter));
        book.setTitle(title);
        book.setAuthor("Autor");
        book.setPrice(new BigDecimal(price));
        book.setStock(stock);
        book.setCategory(category);
        return books.save(book);
    }

    protected int stockOf(Book book) {
        return jdbc.queryForObject("select stock from books where id = ?", Integer.class, book.getId());
    }

    /** Registra un cliente nuevo y devuelve el valor del header Authorization. */
    protected String customer() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        String credentials = "{\"email\":\"%s\",\"password\":\"secreto123\",\"fullName\":\"Ana\"}".formatted(email);
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(credentials))
                .andExpect(status().isCreated());
        return login(email, "secreto123");
    }

    protected String admin() throws Exception {
        return login("admin@example.com", "admin-solo-pruebas");
    }

    private String login(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.<String>read(body, "$.accessToken");
    }

    protected ResultActions getCart(String auth) throws Exception {
        return mvc.perform(get("/api/v1/cart").header("Authorization", auth));
    }

    protected ResultActions addToCart(String auth, Book book, int quantity) throws Exception {
        return mvc.perform(post("/api/v1/cart/items").header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"bookId\":%d,\"quantity\":%d}".formatted(book.getId(), quantity)));
    }

    protected ResultActions setQuantity(String auth, Book book, int quantity) throws Exception {
        return mvc.perform(put("/api/v1/cart/items/" + book.getId()).header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":%d}".formatted(quantity)));
    }

    protected ResultActions removeFromCart(String auth, Book book) throws Exception {
        return mvc.perform(delete("/api/v1/cart/items/" + book.getId()).header("Authorization", auth));
    }

    protected ResultActions checkout(String auth, String expectedTotal) throws Exception {
        return mvc.perform(post("/api/v1/orders").header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"shippingName\":\"Ana Pérez\",\"shippingAddress\":\"Calle 123\",\"expectedTotal\":%s}"
                        .formatted(expectedTotal)));
    }

    protected long orderCount() {
        return jdbc.queryForObject("select count(*) from orders", Long.class);
    }
}
