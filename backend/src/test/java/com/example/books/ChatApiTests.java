package com.example.books;

import com.example.books.chat.ChatAgentGateway;
import com.example.books.chat.ChatService;
import com.example.books.exception.ChatException;
import com.example.books.repository.ChatSessionRepo;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** El chat sobre HTTP real, con el servicio de IA simulado. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "app.chat.enabled=true", "app.chat.max-messages=3", "app.chat.per-ip-per-minute=1000",
        "app.chat.per-ip-per-day=1000", "app.chat.new-sessions-per-day=1000"})
@Import(TestDatabaseConfiguration.class)
class ChatApiTests {

    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired ChatService service;
    @Autowired ChatSessionRepo sessions;
    @MockitoBean ChatAgentGateway gateway;

    private final HttpClient http = HttpClient.newHttpClient();

    private record Chat(String id, String token) {
    }

    @BeforeEach
    void setUp() {
        jdbc.execute("delete from chat_sessions");
        when(gateway.createSession()).thenAnswer(call -> "sesn_" + UUID.randomUUID());
        respond("Hola");
    }

    private void respond(String text) {
        doAnswer(call -> {
            ChatAgentGateway.Listener listener = call.getArgument(3);
            listener.searching();
            listener.message(text);
            return null;
        }).when(gateway).runTurn(anyString(), anyString(), any(), any());
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream, application/problem+json, application/json");
    }

    private HttpResponse<String> call(HttpRequest.Builder request) throws Exception {
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String customer() throws Exception {
        String credentials = "{\"email\":\"%s@example.com\",\"password\":\"secreto123\",\"fullName\":\"Ana\"}"
                .formatted(UUID.randomUUID());
        call(request("/api/v1/auth/register").POST(HttpRequest.BodyPublishers.ofString(credentials)));
        var login = call(request("/api/v1/auth/login").POST(HttpRequest.BodyPublishers.ofString(credentials)));
        return "Bearer " + JsonPath.<String>read(login.body(), "$.accessToken");
    }

    private Chat open(String auth) throws Exception {
        var builder = request("/api/v1/chat/sessions").POST(HttpRequest.BodyPublishers.noBody());
        if (auth != null) {
            builder.header("Authorization", auth);
        }
        var response = call(builder);
        assertThat(response.statusCode()).isEqualTo(201);
        return new Chat(JsonPath.read(response.body(), "$.id"), JsonPath.read(response.body(), "$.chatToken"));
    }

    private HttpRequest.Builder messageRequest(String id, String token, String auth, String text) {
        var builder = request("/api/v1/chat/sessions/" + id + "/messages")
                .POST(HttpRequest.BodyPublishers.ofString("{\"text\":\"%s\"}".formatted(text)));
        if (token != null) {
            builder.header("X-Chat-Token", token);
        }
        if (auth != null) {
            builder.header("Authorization", auth);
        }
        return builder;
    }

    private HttpResponse<String> say(Chat chat, String auth) throws Exception {
        return call(messageRequest(chat.id(), chat.token(), auth, "hola"));
    }

    private HttpResponse<String> remove(Chat chat, String auth) throws Exception {
        var builder = request("/api/v1/chat/sessions/" + chat.id()).DELETE().header("X-Chat-Token", chat.token());
        if (auth != null) {
            builder.header("Authorization", auth);
        }
        return call(builder);
    }

    private static void assertProblem(HttpResponse<String> response, int status, String code) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(JsonPath.<String>read(response.body(), "$.code")).isEqualTo(code);
    }

    @Test
    void streamsTheAnswerAsServerSentEvents() throws Exception {
        var response = say(open(null), null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("text/event-stream");
        assertThat(response.body()).containsSubsequence("event:status", "thinking", "searching",
                "event:message", "{\"text\":\"Hola\"}", "event:done");
    }

    @Test
    void storesOnlyTheHashOfTheTokenAndNoMessages() throws Exception {
        Chat chat = open(null);
        say(chat, null);

        var row = jdbc.queryForMap("select * from chat_sessions");
        assertThat(row.get("token_hash").toString()).hasSize(64).isNotEqualTo(chat.token());
        assertThat(row.get("user_id")).isNull();
        assertThat(row.get("message_count")).isEqualTo(1);
        assertThat(row.values().toString()).doesNotContain("hola", "Hola");
    }

    @Test
    void wrongTokenUnknownIdAndForeignUserAllLookTheSame() throws Exception {
        String owner = customer();
        Chat chat = open(owner);

        assertProblem(call(messageRequest(chat.id(), "otro", owner, "hola")), 404, "NOT_FOUND");
        assertProblem(call(messageRequest(chat.id(), null, owner, "hola")), 404, "NOT_FOUND");
        assertProblem(call(messageRequest(UUID.randomUUID().toString(), chat.token(), owner, "hola")), 404, "NOT_FOUND");
        assertProblem(say(chat, null), 404, "NOT_FOUND");
        assertProblem(say(chat, customer()), 404, "NOT_FOUND");
        assertProblem(remove(chat, null), 404, "NOT_FOUND");
        assertThat(say(chat, owner).statusCode()).isEqualTo(200);
    }

    @Test
    void aBadJwtIsRejected() throws Exception {
        var response = call(request("/api/v1/chat/sessions").header("Authorization", "Bearer nada")
                .POST(HttpRequest.BodyPublishers.noBody()));
        assertThat(response.statusCode()).isEqualTo(401);
    }

    @Test
    void rejectsEmptyAndTooLongMessages() throws Exception {
        Chat chat = open(null);
        assertProblem(call(messageRequest(chat.id(), chat.token(), null, "  ")), 400, "VALIDATION_ERROR");
        assertProblem(call(messageRequest(chat.id(), chat.token(), null, "a".repeat(1001))), 400, "VALIDATION_ERROR");
    }

    @Test
    void stopsAtTheMessageLimit() throws Exception {
        Chat chat = open(null);
        for (int i = 0; i < 3; i++) {
            assertThat(say(chat, null).statusCode()).isEqualTo(200);
        }
        assertProblem(say(chat, null), 429, "CHAT_LIMIT_REACHED");
    }

    @Test
    void onlyOneMessageAtATimePerConversation() throws Exception {
        Chat chat = open(null);
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        doAnswer(call -> {
            entered.countDown();
            release.await(5, TimeUnit.SECONDS);
            return null;
        }).when(gateway).runTurn(anyString(), anyString(), any(), any());

        var first = CompletableFuture.supplyAsync(() -> {
            try {
                return say(chat, null);
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
        });
        assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();
        assertProblem(say(chat, null), 409, "CONFLICT");
        release.countDown();
        assertThat(first.get(5, TimeUnit.SECONDS).body()).contains("event:done");
        assertThat(say(chat, null).statusCode()).isEqualTo(200);
    }

    @Test
    void anAiFailureIsReportedAsAnErrorEventAndTheStoreKeepsWorking() throws Exception {
        doThrow(ChatException.unavailable()).when(gateway).runTurn(anyString(), anyString(), any(), any());
        Chat chat = open(null);

        assertThat(say(chat, null).body()).contains("event:error", "CHAT_UNAVAILABLE").doesNotContain("event:done");
        assertThat(call(request("/api/v1/books").GET()).statusCode()).isEqualTo(200);
    }

    @Test
    void anExhaustedBudgetClosesTheConversation() throws Exception {
        doThrow(ChatException.limitReached()).when(gateway).runTurn(anyString(), anyString(), any(), any());
        Chat chat = open(null);

        assertThat(say(chat, null).body()).contains("CHAT_LIMIT_REACHED");
        assertProblem(say(chat, null), 429, "CHAT_LIMIT_REACHED");
    }

    @Test
    void failingToCreateTheRemoteSessionAnswers503() throws Exception {
        when(gateway.createSession()).thenThrow(ChatException.unavailable());
        assertProblem(call(request("/api/v1/chat/sessions").POST(HttpRequest.BodyPublishers.noBody())),
                503, "CHAT_UNAVAILABLE");
    }

    @Test
    void deletesTheConversationHereAndInTheService() throws Exception {
        String owner = customer();
        Chat chat = open(owner);

        assertThat(remove(chat, owner).statusCode()).isEqualTo(204);
        verify(gateway).deleteSession(anyString());
        assertThat(count()).isZero();
        assertProblem(say(chat, owner), 404, "NOT_FOUND");
    }

    @Test
    void aFailedRemoteDeletionIsRetriedByThePurge() throws Exception {
        doThrow(ChatException.unavailable()).doNothing().when(gateway).deleteSession(anyString());
        Chat chat = open(null);

        assertThat(remove(chat, null).statusCode()).isEqualTo(204);
        assertThat(count()).isOne();
        assertProblem(say(chat, null), 429, "CHAT_LIMIT_REACHED");
        service.purgeInactive();
        assertThat(count()).isZero();
    }

    @Test
    void purgeRemovesOnlyInactiveConversations() throws Exception {
        Chat old = open(null);
        open(null);
        jdbc.update("update chat_sessions set last_message_at = now() - interval '31 days' where id = ?",
                UUID.fromString(old.id()));

        service.purgeInactive();

        assertThat(count()).isOne();
    }

    @Test
    void purgeDoesNotCloseAConversationThatBecameActiveAfterBeingSelected() throws Exception {
        Chat chat = open(null);
        var limit = Instant.now().minus(Duration.ofDays(30));

        assertThat(sessions.claimInactive(UUID.fromString(chat.id()), 3, limit)).isZero();
        assertThat(say(chat, null).statusCode()).isEqualTo(200);
    }

    @Test
    void deletingDuringATurnWaitsForTheCleanup() throws Exception {
        Chat chat = open(null);
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        doAnswer(call -> {
            entered.countDown();
            release.await(5, TimeUnit.SECONDS);
            return null;
        }).when(gateway).runTurn(anyString(), anyString(), any(), any());
        var turn = http.sendAsync(messageRequest(chat.id(), chat.token(), null, "hola").build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();

        assertThat(remove(chat, null).statusCode()).isEqualTo(204);
        verify(gateway, never()).deleteSession(anyString());

        release.countDown();
        turn.get(5, TimeUnit.SECONDS);
        service.purgeInactive();
        verify(gateway).deleteSession(anyString());
        assertThat(count()).isZero();
    }

    @Test
    void corsAllowsTheChatTokenHeader() throws Exception {
        var response = call(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/chat/sessions"))
                .header("Origin", "http://localhost:4200")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "x-chat-token")
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody()));
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Access-Control-Allow-Headers").orElse(""))
                .containsIgnoringCase("x-chat-token");
    }

    private long count() {
        return jdbc.queryForObject("select count(*) from chat_sessions", Long.class);
    }
}
