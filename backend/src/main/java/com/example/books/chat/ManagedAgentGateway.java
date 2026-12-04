package com.example.books.chat;

import com.example.books.exception.ChatException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/** Conduce un turno de Claude Managed Agents (ver docs/spec/08-chatbot.md, "Flujo"). */
class ManagedAgentGateway implements ChatAgentGateway, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(ManagedAgentGateway.class);

    static final int MAX_TOOL_CALLS = 10;
    private static final int MAX_CONNECTIONS = 3;
    private static final String REFUSAL = "No puedo ayudar con eso. Pregúntame por libros, tus pedidos o la tienda.";

    private final SessionApi api;
    private final Duration timeout;
    private final ScheduledExecutorService watchdog = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().daemon().name("chat-watchdog").factory());

    ManagedAgentGateway(SessionApi api, Duration timeout) {
        this.api = api;
        this.timeout = timeout;
    }

    @Override
    public String createSession() {
        try {
            return api.create();
        } catch (RuntimeException ex) {
            throw failure(ex);
        }
    }

    @Override
    public void deleteSession(String sessionId) {
        try {
            api.delete(sessionId);
        } catch (RuntimeException ex) {
            throw failure(ex);
        }
    }

    @Override
    public void runTurn(String sessionId, String text, ToolHandler tools, Listener listener) {
        var turn = new Turn(sessionId, tools, listener);
        var expired = new AtomicBoolean();
        var open = new AtomicReference<SessionApi.EventStream>();
        var alarm = watchdog.schedule(() -> {
            expired.set(true);
            // Solo desbloquea la lectura: la interrupción la hace el propio turno antes de terminar.
            // En otro hilo para que un cierre lento no retrase las alarmas de otros turnos
            Thread.ofVirtual().start(() -> {
                var stream = open.get();
                if (stream != null) {
                    stream.close();
                }
            });
        }, timeout.toMillis(), TimeUnit.MILLISECONDS);
        boolean finished = false;
        try {
            boolean sent = false;
            for (int connection = 0; connection < MAX_CONNECTIONS && !finished && !expired.get(); connection++) {
                // El stream se abre antes de enviar: solo entrega lo que ocurre después
                try (var stream = api.stream(sessionId)) {
                    open.set(stream);
                    // Venció mientras se abría: la alarma pudo no ver este stream
                    if (expired.get()) {
                        break;
                    }
                    if (!sent) {
                        api.sendMessage(sessionId, text);
                        sent = true;
                    } else {
                        var history = api.history(sessionId);
                        // Fuera de plazo no vale como éxito, aunque el historial traiga el turno completo
                        if (expired.get()) {
                            break;
                        }
                        finished = turn.replay(history);
                    }
                    Iterator<Map<String, Object>> events = stream.events();
                    while (!finished && !expired.get() && events.hasNext()) {
                        finished = turn.handle(events.next());
                    }
                } catch (ChatException ex) {
                    throw ex;
                } catch (RuntimeException ex) {
                    if (!sent || connection == MAX_CONNECTIONS - 1) {
                        throw failure(ex);
                    }
                    log.warn("Se cortó el stream del chat; reintentando: {}", ex.getClass().getSimpleName());
                }
            }
            if (!finished) {
                throw ChatException.unavailable();
            }
        } finally {
            alarm.cancel(false);
            // Una sesión a medio turno quedaría esperando una herramienta. Se espera a la interrupción para
            // que no alcance al turno siguiente
            if (!finished) {
                interruptQuietly(sessionId);
            }
        }
    }

    private void interruptQuietly(String sessionId) {
        try {
            api.interrupt(sessionId);
        } catch (RuntimeException ex) {
            log.warn("No se pudo interrumpir la sesión de chat: {}", ex.getClass().getSimpleName());
        }
    }

    private static ChatException failure(RuntimeException ex) {
        // Sin el mensaje del proveedor: podría repetir texto del usuario
        log.warn("Fallo del servicio de IA: {}", ex.getClass().getSimpleName());
        return ChatException.unavailable(ex);
    }

    @Override
    public void close() {
        watchdog.shutdownNow();
    }

    /** Estado de un turno: descarta duplicados y sabe cuándo terminó. */
    private final class Turn {

        private final String sessionId;
        private final ToolHandler tools;
        private final Listener listener;
        private final Set<String> seen = new HashSet<>();
        private final Set<String> answered = new HashSet<>();
        private final Map<String, ToolResult> results = new HashMap<>();
        private boolean started;
        private int toolCalls;

        Turn(String sessionId, ToolHandler tools, Listener listener) {
            this.sessionId = sessionId;
            this.tools = tools;
            this.listener = listener;
        }

        /** Procesa lo ocurrido desde el último mensaje del usuario mientras no había conexión. */
        boolean replay(List<Map<String, Object>> history) {
            int from = -1;
            for (int i = 0; i < history.size(); i++) {
                var event = history.get(i);
                if ("user.message".equals(event.get("type"))) {
                    from = i;
                }
                if ("user.custom_tool_result".equals(event.get("type"))) {
                    answered.add(String.valueOf(event.get("custom_tool_use_id")));
                }
            }
            for (int i = Math.max(from, 0); from >= 0 && i < history.size(); i++) {
                if (handle(history.get(i))) {
                    return true;
                }
            }
            return false;
        }

        /** Devuelve {@code true} cuando el turno terminó. */
        boolean handle(Map<String, Object> event) {
            String type = String.valueOf(event.get("type"));
            Object id = event.get("id");
            // Una herramienta repetida sí se procesa: su resultado puede no haber llegado
            if (id != null && !id.toString().isEmpty() && !seen.add(id.toString())
                    && !type.equals("agent.custom_tool_use")) {
                return false;
            }
            if (type.equals("user.message")) {
                started = true;
                return false;
            }
            // Restos de un turno interrumpido que lleguen antes que nuestro mensaje
            if (!started) {
                return false;
            }
            switch (type) {
                case "agent.custom_tool_use" -> useTool(event);
                case "agent.message" -> publish(event);
                case "session.status_terminated" -> throw ChatException.unavailable();
                case "session.status_idle" -> {
                    return finished(event);
                }
                default -> {
                    // Los demás eventos no cambian el turno
                }
            }
            return false;
        }

        private boolean finished(Map<String, Object> event) {
            String reason = event.get("stop_reason") instanceof Map<?, ?> stop ? String.valueOf(stop.get("type")) : "";
            return switch (reason) {
                case "requires_action" -> false;
                case "end_turn" -> true;
                case "refusal" -> {
                    listener.message(REFUSAL);
                    yield true;
                }
                case "budget_reached" -> throw ChatException.limitReached();
                default -> throw ChatException.unavailable();
            };
        }

        private void useTool(Map<String, Object> event) {
            String id = String.valueOf(event.get("id"));
            if (answered.contains(id)) {
                return;
            }
            ToolResult result = results.get(id);
            if (result == null) {
                result = run(event);
                results.put(id, result);
            }
            api.sendToolResult(sessionId, id, result.content(), result.error());
            answered.add(id);
            listener.thinking();
        }

        @SuppressWarnings("unchecked")
        private ToolResult run(Map<String, Object> event) {
            toolCalls++;
            if (toolCalls > 2 * MAX_TOOL_CALLS) {
                throw ChatException.unavailable();
            }
            if (toolCalls > MAX_TOOL_CALLS) {
                return new ToolResult("TOOL_LIMIT_REACHED: responde con lo que ya tienes", true);
            }
            listener.searching();
            var input = event.get("input") instanceof Map<?, ?> map ? (Map<String, Object>) map
                    : Map.<String, Object>of();
            return tools.execute(String.valueOf(event.get("name")), input);
        }

        private void publish(Map<String, Object> event) {
            if (!(event.get("content") instanceof List<?> blocks)) {
                return;
            }
            var text = new StringBuilder();
            for (Object block : blocks) {
                if (block instanceof Map<?, ?> map && "text".equals(map.get("type"))) {
                    text.append(map.get("text"));
                }
            }
            if (!text.toString().isBlank()) {
                listener.message(text.toString());
            }
        }
    }
}
