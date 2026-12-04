package com.example.books.controller;

import com.example.books.chat.ChatAgentGateway;
import com.example.books.chat.ChatService;
import com.example.books.dto.ChatMessageRequest;
import com.example.books.dto.ChatSessionResponse;
import com.example.books.exception.ChatException;
import com.example.books.model.Role;
import com.example.books.security.CurrentUser;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Chat de ayuda (docs/spec/08-chatbot.md). Admite visitantes y clientes. */
@RestController
@RequestMapping("/api/v1/chat/sessions")
@RequiredArgsConstructor
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);
    private static final String TOKEN_HEADER = "X-Chat-Token";
    /** Mayor que el límite del turno, para que el error lo informe el servicio. */
    private static final long STREAM_TIMEOUT_MS = 90_000;

    private final ChatService service;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    @PostMapping
    public ResponseEntity<ChatSessionResponse> create(@AuthenticationPrincipal Jwt jwt, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.create(customerId(jwt), request.getRemoteAddr()));
    }

    @PostMapping("/{id}/messages")
    public SseEmitter send(@AuthenticationPrincipal Jwt jwt,
                           @PathVariable("id") UUID id,
                           @RequestHeader(name = TOKEN_HEADER, required = false) String token,
                           @Valid @RequestBody ChatMessageRequest body,
                           HttpServletRequest request) {
        // Los errores previos al stream salen como ProblemDetail con su estado HTTP
        var turn = service.prepare(id, token, customerId(jwt), request.getRemoteAddr(), body.text());
        var emitter = new SseEmitter(STREAM_TIMEOUT_MS);
        executor.execute(() -> stream(turn, emitter));
        return emitter;
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal Jwt jwt,
                                       @PathVariable("id") UUID id,
                                       @RequestHeader(name = TOKEN_HEADER, required = false) String token) {
        service.delete(id, token, customerId(jwt));
        return ResponseEntity.noContent().build();
    }

    private void stream(ChatService.PendingTurn turn, SseEmitter emitter) {
        var events = new Events(emitter);
        String last;
        Object data;
        try {
            events.thinking();
            turn.run(events);
            last = "done";
            data = Map.of();
        } catch (ChatException ex) {
            last = "error";
            data = problem(ex);
        } catch (RuntimeException ex) {
            log.error("Falló un turno del chat", ex);
            last = "error";
            data = problem(ChatException.unavailable());
        } finally {
            // Antes del último evento: el cliente puede enviar otro mensaje en cuanto lo reciba
            turn.release();
        }
        events.send(last, data);
        emitter.complete();
    }

    private static ProblemDetail problem(ChatException ex) {
        var problem = ProblemDetail.forStatusAndDetail(ex.getStatus(), ex.getMessage());
        problem.setProperty("code", ex.getCode());
        return problem;
    }

    /** Un administrador no tiene pedidos propios: conversa como visitante. */
    private static Long customerId(Jwt jwt) {
        return jwt != null && Role.CUSTOMER.name().equals(jwt.getClaimAsString("role")) ? CurrentUser.id(jwt) : null;
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }

    private static final class Events implements ChatAgentGateway.Listener {

        private final SseEmitter emitter;
        private boolean disconnected;

        Events(SseEmitter emitter) {
            this.emitter = emitter;
        }

        @Override
        public void searching() {
            send("status", Map.of("state", "searching"));
        }

        @Override
        public void thinking() {
            send("status", Map.of("state", "thinking"));
        }

        @Override
        public void message(String text) {
            send("message", Map.of("text", text));
        }

        /** Si el navegador se fue, el turno termina igual para no dejar la sesión a medias. */
        void send(String name, Object data) {
            if (disconnected) {
                return;
            }
            try {
                emitter.send(SseEmitter.event().name(name).data(data, MediaType.APPLICATION_JSON));
            } catch (IOException | IllegalStateException ex) {
                disconnected = true;
            }
        }
    }
}
