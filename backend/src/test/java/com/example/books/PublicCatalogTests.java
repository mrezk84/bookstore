package com.example.books;

import com.example.books.model.Book;
import com.example.books.model.Category;
import com.example.books.repository.BookRepo;
import com.example.books.repository.CategoryRepo;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Contrato público de /api/v1/books y /api/v1/categories (RF-01 a RF-03). */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureMockMvc
@Import(TestDatabaseConfiguration.class)
class PublicCatalogTests {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired BookRepo books;
    @Autowired CategoryRepo categories;
    @Autowired EntityManagerFactory entityManagerFactory;

    Category novel;
    Category history;
    long soldOutId;
    long disabledId;

    @BeforeEach
    void data() {
        TestData.clearSales(jdbc);
        books.deleteAll();
        categories.deleteAll();
        novel = categories.save(new Category(null, "Novela"));
        history = categories.save(new Category(null, "Historia"));
        save("9780000000011", "Árbol de agua", "Marta Ruiz", "20.00", 3, novel, true);
        soldOutId = save("9780000000028", "Bitácora 100%", "Juan Pérez", "10.00", 0, novel, true);
        save("9780000000035", "Crónica del puerto", "Marta Ruiz", "30.00", 5, history, true);
        disabledId = save("9780000000042", "Archivo oculto", "Marta Ruiz", "5.00", 5, history, false);
    }

    @Test
    void listsEnabledBooksByTitleWithPageData() throws Exception {
        mvc.perform(get("/api/v1/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(3)))
                .andExpect(jsonPath("$.content[*].title",
                        contains("Árbol de agua", "Bitácora 100%", "Crónica del puerto")))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(12))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void summariesShowAvailabilityButNotStock() throws Exception {
        mvc.perform(get("/api/v1/books").param("q", "bitácora"))
                .andExpect(jsonPath("$.content[0].available").value(false))
                .andExpect(jsonPath("$.content[0].category.name").value("Novela"))
                .andExpect(jsonPath("$.content[0].stock").doesNotExist())
                .andExpect(jsonPath("$.content[0].isbn").doesNotExist());
    }

    @ParameterizedTest
    @CsvSource({
            "ÁRBOL, Árbol de agua",       // título, sin distinguir mayúsculas
            "pérez, Bitácora 100%",       // autor
            "0000035, Crónica del puerto", // ISBN
            "100%, Bitácora 100%"
    })
    void searchesByTitleAuthorOrIsbn(String text, String expected) throws Exception {
        mvc.perform(get("/api/v1/books").param("q", text))
                .andExpect(jsonPath("$.content[*].title", contains(expected)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"_", "\\", "' or 1=1 --"})
    void specialCharactersAreLiteralText(String text) throws Exception {
        mvc.perform(get("/api/v1/books").param("q", text))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", empty()));
    }

    @Test
    void combinesCategoryAndText() throws Exception {
        mvc.perform(get("/api/v1/books").param("q", "marta").param("categoryId", history.getId().toString()))
                .andExpect(jsonPath("$.content[*].title", contains("Crónica del puerto")));
    }

    @Test
    void sortsAndPaginates() throws Exception {
        mvc.perform(get("/api/v1/books").param("sort", "price,desc").param("size", "2").param("page", "1"))
                .andExpect(jsonPath("$.content[*].title", contains("Bitácora 100%")))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @ParameterizedTest
    @CsvSource({
            "size,0", "size,101", "page,-1", "page,abc", "categoryId,abc",
            "sort,stock", "sort,'title,arriba'", "sort,passwordHash"
    })
    void rejectsInvalidParameters(String name, String value) throws Exception {
        mvc.perform(get("/api/v1/books").param(name, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value(name))
                .andExpect(jsonPath("$.errors[0].message", org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("java."))));
    }

    @Test
    void rejectsTooLongSearches() throws Exception {
        mvc.perform(get("/api/v1/books").param("q", "a".repeat(101))).andExpect(status().isBadRequest());
    }

    @Test
    void showsTheDetailOfAnEnabledBook() throws Exception {
        mvc.perform(get("/api/v1/books/" + soldOutId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isbn").value("9780000000028"))
                .andExpect(jsonPath("$.stock").value(0))
                .andExpect(jsonPath("$.category.name").value("Novela"));
    }

    @Test
    void hidesDisabledBooks() throws Exception {
        mvc.perform(get("/api/v1/books/" + disabledId)).andExpect(status().isNotFound());
    }

    @Test
    void listsCategoriesByName() throws Exception {
        mvc.perform(get("/api/v1/categories"))
                .andExpect(jsonPath("$[*].name", contains("Historia", "Novela")));
    }

    @Test
    void oldReadRoutesNoLongerExist() throws Exception {
        mvc.perform(get("/v1/books")).andExpect(status().isUnauthorized());
        mvc.perform(get("/v1/categories")).andExpect(status().isUnauthorized());
    }

    @Test
    void listingDoesNotQueryOncePerBook() throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        mvc.perform(get("/api/v1/books").param("size", "2")).andExpect(status().isOk());

        // Una consulta para la página (con categorías) y otra para el total
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
    }

    private long save(String isbn, String title, String author, String price, int stock,
                      Category category, boolean enabled) {
        Book book = new Book();
        book.setIsbn(isbn);
        book.setTitle(title);
        book.setAuthor(author);
        book.setPrice(new BigDecimal(price));
        book.setStock(stock);
        book.setCategory(category);
        book.setEnabled(enabled);
        return books.save(book).getId();
    }
}
