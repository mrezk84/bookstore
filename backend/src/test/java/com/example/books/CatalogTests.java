package com.example.books;

import com.example.books.model.Category;
import com.example.books.repository.BookRepo;
import com.example.books.repository.CategoryRepo;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestDatabaseConfiguration.class)
@WithMockUser(roles = "ADMIN")
class CatalogTests {

    @Autowired MockMvc mvc;
    @Autowired BookRepo books;
    @Autowired CategoryRepo categories;
    @Autowired JdbcTemplate jdbc;

    long categoryId;

    @BeforeEach
    void data() {
        TestData.clearSales(jdbc);
        books.deleteAll();
        categories.deleteAll();
        categoryId = categories.save(new Category(null, "Novela")).getId();
    }

    @Test
    void idAndDatesAreAssignedByTheServer() throws Exception {
        send(HttpMethod.POST, "/api/v1/admin/books", book("9780000000011", categoryId)
                .replaceFirst("\\{", "{\"id\":999,\"createdAt\":\"2000-01-01T00:00:00Z\","))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(org.hamcrest.Matchers.not(999)))
                .andExpect(jsonPath("$.createdAt").doesNotExist())
                .andExpect(jsonPath("$.category.name").value("Novela"))
                .andExpect(jsonPath("$.enabled").value(true));
    }

    @Test
    void updateKeepsTheCreationDate() throws Exception {
        String created = send(HttpMethod.POST, "/api/v1/admin/books", book("9780000000011", categoryId))
                .andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(created, "$.id");
        // Se lee de la base para comparar con la misma precisión
        var before = books.findById(id.longValue()).orElseThrow();

        send(HttpMethod.PUT, "/api/v1/admin/books/" + id, withoutStock(book("9780000000028", categoryId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isbn").value("9780000000028"));

        var after = books.findById(id.longValue()).orElseThrow();
        assertThat(after.getCreatedAt()).isEqualTo(before.getCreatedAt());
        assertThat(after.getUpdatedAt()).isAfter(before.getUpdatedAt());
    }

    @Test
    void invalidBooksAreRejected() throws Exception {
        for (String body : new String[]{
                "{}",
                book("123", categoryId),
                book("9780000000011", categoryId).replace("15.50", "-1"),
                book("9780000000011", 987654L),
                book("9780000000011", categoryId).replace(",\"categoryId\":" + categoryId, ""),
                book("9780000000011", categoryId).replace("{\"isbn\"", "{\"coverUrl\":\"javascript:alert(1)\",\"isbn\"")}) {
            send(HttpMethod.POST, "/api/v1/admin/books", body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
    }

    @Test
    void editingWithoutEnabledKeepsTheCurrentValue() throws Exception {
        String disabled = book("9780000000011", categoryId).replace("{\"isbn\"", "{\"enabled\":false,\"isbn\"");
        String created = send(HttpMethod.POST, "/api/v1/admin/books", disabled).andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(created, "$.id");

        send(HttpMethod.PUT, "/api/v1/admin/books/" + id, withoutStock(book("9780000000011", categoryId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));
    }

    @Test
    void duplicatesAreConflicts() throws Exception {
        send(HttpMethod.POST, "/api/v1/admin/books", book("9780000000011", categoryId)).andExpect(status().isCreated());
        send(HttpMethod.POST, "/api/v1/admin/books", book("9780000000011", categoryId))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ISBN_TAKEN"));
        send(HttpMethod.POST, "/api/v1/admin/categories", "{\"name\":\"NOVELA\"}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CATEGORY_NAME_TAKEN"));
        send(HttpMethod.POST, "/api/v1/admin/categories", "{\"name\":\"Épica\"}").andExpect(status().isCreated());
        send(HttpMethod.POST, "/api/v1/admin/categories", "{\"name\":\"ÉPICA\"}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CATEGORY_NAME_TAKEN"));
    }

    @Test
    void missingResourcesAreNotFound() throws Exception {
        mvc.perform(get("/api/v1/books/987654"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        for (String url : new String[]{"/api/v1/admin/books/987654", "/api/v1/admin/categories/987654"}) {
            mvc.perform(delete(url)).andExpect(status().isNotFound());
        }
        send(HttpMethod.PUT, "/api/v1/admin/books/987654", withoutStock(book("9780000000011", categoryId)))
                .andExpect(status().isNotFound());
        send(HttpMethod.PUT, "/api/v1/admin/categories/987654", "{\"name\":\"Otra\"}").andExpect(status().isNotFound());
    }

    @Test
    void databaseEnforcesTheRules() {
        assertThatThrownBy(() -> jdbc.update("""
                insert into books (isbn, title, author, price, stock, category_id)
                values ('9780000000011', 't', 'a', 10, -1, ?)""", categoryId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private ResultActions send(HttpMethod method, String url, String body) throws Exception {
        return mvc.perform(request(method, url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    /** Al editar el stock no se acepta: se ajusta con PATCH. */
    private static String withoutStock(String body) {
        return body.replace(",\"stock\":3", "");
    }

    private static String book(String isbn, long categoryId) {
        return """
                {"isbn":"%s","title":"Título","author":"Autor","price":15.50,"stock":3,"categoryId":%d}"""
                .formatted(isbn, categoryId);
    }
}
