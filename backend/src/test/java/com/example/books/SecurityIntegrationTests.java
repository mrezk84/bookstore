package com.example.books;

import com.example.books.model.Book;
import com.example.books.model.Category;
import com.example.books.model.Role;
import com.example.books.repository.BookRepo;
import com.example.books.repository.CategoryRepo;
import com.example.books.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import javax.crypto.spec.SecretKeySpec;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityIntegrationTests {

    private static final String BOOK_JSON =
            "{\"idBook\":2,\"title\":\"Nuevo\",\"category\":{\"idCategory\":1},\"enable\":true}";

    @Autowired MockMvc mvc;
    @Autowired BookRepo books;
    @Autowired CategoryRepo categories;
    @Autowired UserRepository users;
    @Autowired JwtEncoder encoder;

    @BeforeEach
    void data() {
        books.deleteAll();
        categories.deleteAll();
        Category category = categories.save(new Category(1, "Novela"));
        books.save(new Book(1, "1984", category, true));
    }

    // --- Catálogo ---

    @Test
    void anyoneCanReadTheCatalog() throws Exception {
        for (String url : new String[]{"/v1/books", "/v1/books/1", "/v1/categories", "/v1/categories/1"}) {
            mvc.perform(get(url)).andExpect(status().isOk());
        }
    }

    @ParameterizedTest
    @CsvSource({
            "POST,/v1/books", "PUT,/v1/books/1", "PATCH,/v1/books/1", "DELETE,/v1/books/1",
            "POST,/v1/categories", "PUT,/v1/categories/1", "DELETE,/v1/categories/1"
    })
    void writingRequiresAdmin(String method, String url) throws Exception {
        mvc.perform(request(HttpMethod.valueOf(method), url)
                        .contentType(MediaType.APPLICATION_JSON).content(BOOK_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mvc.perform(request(HttpMethod.valueOf(method), url)
                        .header("Authorization", "Bearer " + customerToken())
                        .contentType(MediaType.APPLICATION_JSON).content(BOOK_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("1984");
        assertThat(categories.findAll()).extracting(Category::getName).containsExactly("Novela");
    }

    @Test
    void adminCanCreateUpdateAndDeleteBooks() throws Exception {
        String bearer = "Bearer " + adminToken();
        mvc.perform(post("/v1/books").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content(BOOK_JSON))
                .andExpect(status().isCreated());
        mvc.perform(put("/v1/books/2").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content(BOOK_JSON.replace("Nuevo", "Editado")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Editado"));
        mvc.perform(delete("/v1/books/2").header("Authorization", bearer))
                .andExpect(status().isNoContent());
    }

    @Test
    void deletingACategoryInUseIsAConflict() throws Exception {
        mvc.perform(delete("/v1/categories/1").header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    @Test
    void undeclaredRoutesAreDenied() throws Exception {
        mvc.perform(get("/otra-ruta")).andExpect(status().isUnauthorized());
        mvc.perform(get("/otra-ruta").header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isForbidden());
    }

    @Test
    void basicAuthIsNoLongerAccepted() throws Exception {
        mvc.perform(delete("/v1/books/1").header("Authorization",
                        "Basic YWRtaW5AZXhhbXBsZS5jb206YWRtaW4tc29sby1wcnVlYmFz"))
                .andExpect(status().isUnauthorized());
    }

    // --- Tokens ---

    @Test
    void tamperedTokenIsRejected() throws Exception {
        String[] admin = adminToken().split("\\.");
        String[] customer = customerToken().split("\\.");
        // Contenido de administrador con la firma de otro token
        assertRejected(admin[0] + "." + admin[1] + "." + customer[2]);
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() throws Exception {
        JwtEncoder other = NimbusJwtEncoder.withSecretKey(new SecretKeySpec(
                "otra-clave-distinta-0123456789-abcdefghij".getBytes(), "HmacSHA256")).build();
        assertRejected(forge(other, "bookstore", Instant.now().plusSeconds(600)));
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        assertRejected(forge(encoder, "bookstore", Instant.now().minusSeconds(600)));
    }

    @Test
    void tokenFromAnotherIssuerIsRejected() throws Exception {
        assertRejected(forge(encoder, "otro", Instant.now().plusSeconds(600)));
    }

    // --- Cuentas ---

    @Test
    void registrationNeverCreatesAdminsNorReturnsThePassword() throws Exception {
        String email = randomEmail();
        register("{\"email\":\"" + email + "\",\"password\":\"secreto123\",\"fullName\":\"Ana\",\"role\":\"ADMIN\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        assertThat(users.findByEmail(email).orElseThrow().getPasswordHash()).startsWith("$2");
    }

    @Test
    void duplicatedEmailIsRejectedIgnoringCase() throws Exception {
        String email = randomEmail();
        register(registration(email, "secreto123")).andExpect(status().isCreated());
        register(registration(email.toUpperCase(), "secreto123"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));
    }

    @Test
    void invalidRegistrationIsRejected() throws Exception {
        for (String body : new String[]{
                registration("no-es-un-email", "secreto123"),
                registration(randomEmail(), "corta"),
                registration(randomEmail(), "ñ".repeat(37))}) { // 74 bytes
            register(body).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
    }

    @Test
    void wrongPasswordAndUnknownEmailLookTheSame() throws Exception {
        for (String body : new String[]{
                login("admin@example.com", "incorrecta"),
                login("nadie@example.com", "incorrecta")}) {
            mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                    .andExpect(jsonPath("$.detail").value("Email o contraseña incorrectos"));
        }
    }

    // --- CORS ---

    @Test
    void corsOnlyAllowsConfiguredOrigins() throws Exception {
        mvc.perform(options("/v1/books/1").header("Origin", "http://localhost:4200")
                        .header("Access-Control-Request-Method", "DELETE"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4200"));
        mvc.perform(options("/v1/books/1").header("Origin", "http://malicioso.example")
                        .header("Access-Control-Request-Method", "DELETE"))
                .andExpect(status().isForbidden());
    }

    // --- Ayudas ---

    private void assertRejected(String token) throws Exception {
        mvc.perform(delete("/v1/books/1").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        assertThat(books.existsById(1)).isTrue();
    }

    private static String forge(JwtEncoder jwtEncoder, String issuer, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer).subject("1").claim("role", Role.ADMIN.name())
                .issuedAt(expiresAt.minusSeconds(60)).expiresAt(expiresAt)
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    private String adminToken() throws Exception {
        return tokenFor("admin@example.com", "admin-solo-pruebas");
    }

    private String customerToken() throws Exception {
        String email = randomEmail();
        register(registration(email, "secreto123")).andExpect(status().isCreated());
        return tokenFor(email, "secreto123");
    }

    private String tokenFor(String email, String password) throws Exception {
        String response = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(login(email, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.accessToken");
    }

    private ResultActions register(String body) throws Exception {
        return mvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String registration(String email, String password) {
        return "{\"email\":\"%s\",\"password\":\"%s\",\"fullName\":\"Ana\"}".formatted(email, password);
    }

    private static String login(String email, String password) {
        return "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password);
    }

    private static String randomEmail() {
        return UUID.randomUUID() + "@example.com";
    }
}
