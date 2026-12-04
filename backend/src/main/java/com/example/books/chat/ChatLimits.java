package com.example.books.chat;

import com.example.books.exception.ChatException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Límites en memoria: valen para una sola instancia y se reinician con el backend. El límite de gasto
 * del workspace en la consola de Anthropic es la red de seguridad.
 */
@Component
class ChatLimits {

    private static final Duration MINUTE = Duration.ofMinutes(1);

    private final ChatProperties properties;
    private final Clock clock;
    private final Map<String, Usage> usageByKey = new HashMap<>();
    private final Set<UUID> busy = ConcurrentHashMap.newKeySet();
    private LocalDate day;
    private int sessionsToday;

    private static final class Usage {
        private final Deque<Instant> lastMinute = new ArrayDeque<>();
        private int today;
    }

    @org.springframework.beans.factory.annotation.Autowired
    ChatLimits(ChatProperties properties) {
        this(properties, Clock.systemUTC());
    }

    ChatLimits(ChatProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    synchronized void message(String ip) {
        perIp("message:" + ip);
    }

    /** Además del tope diario de la tienda, evita que una sola IP lo agote. */
    synchronized void newSession(String ip) {
        perIp("session:" + ip);
        if (sessionsToday >= properties.newSessionsPerDay()) {
            throw ChatException.limitReached();
        }
        sessionsToday++;
    }

    private void perIp(String key) {
        Instant now = clock.instant();
        LocalDate today = LocalDate.ofInstant(now, ZoneOffset.UTC);
        if (!today.equals(day)) {
            day = today;
            // La ventana por minuto cruza la medianoche; solo salen las entradas ya vencidas
            usageByKey.values().forEach(usage -> {
                expire(usage, now);
                usage.today = 0;
            });
            usageByKey.values().removeIf(usage -> usage.lastMinute.isEmpty());
            sessionsToday = 0;
        }
        Usage usage = usageByKey.computeIfAbsent(key, k -> new Usage());
        expire(usage, now);
        if (usage.lastMinute.size() >= properties.perIpPerMinute() || usage.today >= properties.perIpPerDay()) {
            throw ChatException.rateLimited();
        }
        usage.lastMinute.addLast(now);
        usage.today++;
    }

    private static void expire(Usage usage, Instant now) {
        while (!usage.lastMinute.isEmpty() && !usage.lastMinute.peekFirst().isAfter(now.minus(MINUTE))) {
            usage.lastMinute.removeFirst();
        }
    }

    /** Un solo mensaje a la vez por conversación. */
    void acquire(UUID sessionId) {
        if (!tryAcquire(sessionId)) {
            throw ChatException.busy();
        }
    }

    boolean tryAcquire(UUID sessionId) {
        return busy.add(sessionId);
    }

    void release(UUID sessionId) {
        busy.remove(sessionId);
    }
}
