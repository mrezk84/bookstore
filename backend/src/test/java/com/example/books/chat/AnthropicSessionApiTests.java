package com.example.books.chat;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** El SDK contra un servidor local: comprueba lo que se envía sin llamar a Anthropic. */
class AnthropicSessionApiTests {

    private final List<String> requests = new ArrayList<>();
    private HttpServer server;
    private AnthropicClient client;
    private AnthropicSessionApi api;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            requests.add(exchange.getRequestMethod() + " " + path + " "
                    + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            boolean stream = path.endsWith("/stream");
            String body = stream
                    ? "event: agent.message\ndata: {\"id\":\"e1\",\"type\":\"agent.message\","
                    + "\"content\":[{\"type\":\"text\",\"text\":\"Hola\"}]}\n\n"
                    : "{\"id\":\"sesn_1\",\"data\":[]}";
            exchange.getResponseHeaders().add("Content-Type", stream ? "text/event-stream" : "application/json");
            int status = exchange.getRequestMethod().equals("DELETE") ? 404 : 200;
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        client = AnthropicOkHttpClient.builder()
                .apiKey("clave-de-prueba")
                .baseUrl("http://127.0.0.1:" + server.getAddress().getPort())
                .maxRetries(0)
                .build();
        var properties = new ChatProperties(true, "clave-de-prueba", "agent_1", "env_1", 25, 20, 10, 100, 200,
                Duration.ofSeconds(5), Duration.ofDays(30));
        api = new AnthropicSessionApi(client, properties);
        assertThat(properties.toString()).doesNotContain("clave-de-prueba");
    }

    @AfterEach
    void stop() {
        client.close();
        server.stop(0);
    }

    @Test
    void createsTheSessionWithItsBudgetInCents() {
        assertThat(api.create()).isEqualTo("sesn_1");

        assertThat(requests.getFirst()).startsWith("POST /v1/sessions ")
                .contains("\"agent\":\"agent_1\"", "\"environment_id\":\"env_1\"")
                .contains("\"type\":\"limit\"", "\"amount\":\"25\"", "\"currency\":\"USD\"");
    }

    @Test
    void sendsTheEventsTheAgentExpects() {
        api.sendMessage("sesn_1", "hola");
        api.sendToolResult("sesn_1", "evt_1", "[]", true);
        api.interrupt("sesn_1");

        assertThat(requests).allMatch(r -> r.startsWith("POST /v1/sessions/sesn_1/events "));
        assertThat(requests.get(0)).contains("\"type\":\"user.message\"", "\"text\":\"hola\"");
        assertThat(requests.get(1)).contains("\"type\":\"user.custom_tool_result\"",
                "\"custom_tool_use_id\":\"evt_1\"", "\"is_error\":true");
        assertThat(requests.get(2)).contains("\"type\":\"user.interrupt\"");
    }

    @Test
    void decodesStreamedEvents() {
        try (var stream = api.stream("sesn_1")) {
            var event = stream.events().next();
            assertThat(event).containsEntry("id", "e1").containsEntry("type", "agent.message");
            assertThat((List<?>) event.get("content")).first().isEqualTo(Map.of("type", "text", "text", "Hola"));
        }
    }

    /** El tiempo límite del turno depende de esto: cerrar desde otro hilo desbloquea la lectura. */
    @Test
    @Timeout(10)
    void closingTheStreamUnblocksAPendingRead() throws Exception {
        server.removeContext("/");
        server.createContext("/", exchange -> {
            exchange.getResponseHeaders().add("Content-Type", "text/event-stream");
            exchange.sendResponseHeaders(200, 0);
            exchange.getResponseBody().flush();
        });
        var stream = api.stream("sesn_1");
        var reading = CompletableFuture.supplyAsync(() -> stream.events().hasNext());
        Thread.sleep(300);
        assertThat(reading).isNotDone();

        stream.close();

        reading.handle((more, error) -> more).get(5, TimeUnit.SECONDS);
    }

    @Test
    void deletingAMissingSessionIsNotAnError() {
        api.delete("sesn_1");
        assertThat(requests.getFirst()).startsWith("DELETE /v1/sessions/sesn_1 ");
    }
}
