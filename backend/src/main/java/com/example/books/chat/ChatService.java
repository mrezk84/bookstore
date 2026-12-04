package com.example.books.chat;

import com.example.books.dto.ChatSessionResponse;
import com.example.books.exception.ChatException;
import com.example.books.exception.NotFoundException;
import com.example.books.model.ChatSession;
import com.example.books.repository.ChatSessionRepo;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Objects;
import java.util.UUID;

/** Sin transacción propia: no se retiene una conexión a la base mientras responde el servicio de IA. */
@Service
@RequiredArgsConstructor
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    private final ChatSessionRepo sessions;
    private final ChatAgentGateway gateway;
    private final ChatToolExecutor tools;
    private final ChatLimits limits;
    private final ChatProperties properties;
    private final SecureRandom random = new SecureRandom();

    /** Un mensaje ya validado y contado, pendiente de ejecutar. */
    public interface PendingTurn {
        void run(ChatAgentGateway.Listener listener);

        /** Libera la conversación; debe llamarse siempre, haya corrido o no. */
        void release();
    }

    /** @param userId cliente autenticado, o nulo para una conversación anónima */
    public ChatSessionResponse create(Long userId, String ip) {
        requireEnabled();
        limits.newSession(ip);
        byte[] secret = new byte[32];
        random.nextBytes(secret);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
        var session = save(userId, hash(token), gateway.createSession());
        return new ChatSessionResponse(session.getId(), token);
    }

    /** Sin registro local nadie borraría la sesión remota, así que se borra si no se puede guardar. */
    private ChatSession save(Long userId, String tokenHash, String agentSessionId) {
        try {
            return sessions.save(new ChatSession(userId, tokenHash, agentSessionId));
        } catch (RuntimeException ex) {
            try {
                gateway.deleteSession(agentSessionId);
            } catch (ChatException cleanup) {
                log.warn("Quedó sin borrar la sesión remota {}", agentSessionId);
            }
            throw ex;
        }
    }

    public PendingTurn prepare(UUID id, String token, Long userId, String ip, String text) {
        ChatSession session = owned(id, token, userId);
        requireEnabled();
        limits.acquire(id);
        try {
            limits.message(ip);
            if (sessions.reserveMessage(id, properties.maxMessages(), Instant.now()) == 0) {
                throw ChatException.limitReached();
            }
        } catch (RuntimeException ex) {
            limits.release(id);
            throw ex;
        }
        return new PendingTurn() {
            @Override
            public void run(ChatAgentGateway.Listener listener) {
                try {
                    gateway.runTurn(session.getAgentSessionId(), text,
                            (name, input) -> tools.execute(session.getUserId(), name, input), listener);
                } catch (ChatException ex) {
                    // Presupuesto agotado: la sesión remota ya no acepta mensajes
                    if ("CHAT_LIMIT_REACHED".equals(ex.getCode())) {
                        sessions.exhaust(id, properties.maxMessages());
                    }
                    throw ex;
                }
            }

            @Override
            public void release() {
                limits.release(id);
            }
        };
    }

    public void delete(UUID id, String token, Long userId) {
        ChatSession session = owned(id, token, userId);
        // Con un mensaje en curso no se borra bajo sus pies: queda marcada para la limpieza
        boolean removed = false;
        if (limits.tryAcquire(id)) {
            try {
                removed = remove(session);
            } finally {
                limits.release(id);
            }
        }
        if (!removed) {
            sessions.markForDeletion(id, properties.maxMessages(), Instant.EPOCH);
        }
    }

    /** Borra las conversaciones inactivas; las que fallen se reintentan en la siguiente pasada. */
    @Scheduled(initialDelayString = "PT5M", fixedDelayString = "P1D")
    public void purgeInactive() {
        if (!properties.enabled()) {
            return;
        }
        Instant limit = Instant.now().minus(properties.retention());
        sessions.findByLastMessageAtBefore(limit).forEach(session -> purge(session, limit));
    }

    private void purge(ChatSession session, Instant limit) {
        UUID id = session.getId();
        if (!limits.tryAcquire(id)) {
            return;
        }
        try {
            if (sessions.claimInactive(id, properties.maxMessages(), limit) == 1) {
                remove(session);
            }
        } finally {
            limits.release(id);
        }
    }

    private boolean remove(ChatSession session) {
        try {
            gateway.deleteSession(session.getAgentSessionId());
        } catch (ChatException ex) {
            log.warn("No se pudo borrar la conversación {}; se reintentará", session.getId());
            return false;
        }
        sessions.deleteById(session.getId());
        return true;
    }

    /** Un id, token o dueño equivocados responden igual: 404. */
    private ChatSession owned(UUID id, String token, Long userId) {
        return sessions.findById(id)
                .filter(s -> token != null && MessageDigest.isEqual(
                        s.getTokenHash().getBytes(StandardCharsets.US_ASCII),
                        hash(token).getBytes(StandardCharsets.US_ASCII)))
                .filter(s -> s.getUserId() == null || Objects.equals(s.getUserId(), userId))
                .orElseThrow(() -> new NotFoundException("Conversación no encontrada"));
    }

    private void requireEnabled() {
        if (!properties.enabled()) {
            throw ChatException.unavailable();
        }
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
