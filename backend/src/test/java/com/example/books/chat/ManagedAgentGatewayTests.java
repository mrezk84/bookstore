package com.example.books.chat;

import com.example.books.exception.ChatException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.CountDownLatch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ManagedAgentGatewayTests {

    private static final Map<String, Object> USER = Map.of("id", "e0", "type", "user.message");

    private final FakeApi api = new FakeApi();
    private final List<String> heard = new ArrayList<>();

    private final ChatAgentGateway.Listener listener = new ChatAgentGateway.Listener() {
        @Override
        public void searching() {
            heard.add("searching");
        }

        @Override
        public void thinking() {
            heard.add("thinking");
        }

        @Override
        public void message(String text) {
            heard.add(text);
        }
    };

    private void run(Duration timeout) {
        try (var gateway = new ManagedAgentGateway(api, timeout)) {
            gateway.runTurn("s1", "hola",
                    (name, input) -> new ChatAgentGateway.ToolResult(name + input, false), listener);
        }
    }

    private void run() {
        run(Duration.ofSeconds(5));
    }

    private static Map<String, Object> tool(String id) {
        return Map.of("id", id, "type", "agent.custom_tool_use", "name", "get_book", "input", Map.of("bookId", 1));
    }

    private static Map<String, Object> said(String id, String text) {
        return Map.of("id", id, "type", "agent.message", "content", List.of(Map.of("type", "text", "text", text)));
    }

    private static Map<String, Object> idle(String id, String reason) {
        return Map.of("id", id, "type", "session.status_idle", "stop_reason", Map.of("type", reason));
    }

    @Test
    void opensTheStreamBeforeSendingAndAnswersTools() {
        api.stream(USER, tool("e1"), idle("e2", "requires_action"), said("e3", "Listo"), idle("e4", "end_turn"));

        run();

        assertThat(api.calls).containsExactly("stream", "message:hola", "result:e1:get_book{bookId=1}:false");
        assertThat(heard).containsExactly("searching", "thinking", "Listo");
    }

    @Test
    void ignoresLeftoversOfAPreviousTurn() {
        api.stream(idle("old", "end_turn"), USER, said("e1", "Hola"), idle("e2", "end_turn"));

        run();

        assertThat(heard).containsExactly("Hola");
    }

    @Test
    void reconnectsWithoutRepeatingEvents() {
        // El primer stream se corta; el historial trae lo ya visto, lo perdido y turnos anteriores
        api.stream(USER, said("e1", "Uno"));
        api.history = List.of(Map.of("id", "h0", "type", "user.message"), said("h1", "Antiguo"), USER,
                said("e1", "Uno"), tool("e2"));
        api.stream(said("e3", "Dos"), idle("e4", "end_turn"));

        run();

        assertThat(heard).containsExactly("Uno", "searching", "thinking", "Dos");
        assertThat(api.calls).filteredOn(call -> call.startsWith("message")).hasSize(1);
        assertThat(api.calls).filteredOn(call -> call.startsWith("result")).hasSize(1);
    }

    @Test
    void aTurnRecoveredFromHistoryAfterTheDeadlineFails() {
        api.stream(USER);
        api.history = List.of(USER, said("e1", "Tarde"), idle("e2", "end_turn"));
        api.historyDelay = Duration.ofMillis(400);
        api.stream();

        assertThatThrownBy(() -> run(Duration.ofMillis(100))).isInstanceOfSatisfying(ChatException.class,
                ex -> assertThat(ex.getCode()).isEqualTo("CHAT_UNAVAILABLE"));

        assertThat(heard).isEmpty();
        assertThat(api.calls).last().isEqualTo("interrupt");
    }

    @Test
    void doesNotRunAgainAToolThatWasAlreadyAnswered() {
        api.stream(USER);
        api.history = List.of(USER, tool("e1"),
                Map.of("id", "r1", "type", "user.custom_tool_result", "custom_tool_use_id", "e1"));
        api.stream(idle("e2", "end_turn"));

        run();

        assertThat(api.calls).noneMatch(call -> call.startsWith("result"));
    }

    @Test
    void resendsAResultThatDidNotArriveWithoutRunningTheToolAgain() {
        api.stream(USER, tool("e1"));
        api.failedResults = 1;
        api.history = List.of(USER, tool("e1"));
        api.stream(tool("e1"), idle("e2", "end_turn"));

        run();

        assertThat(api.calls).filteredOn(call -> call.startsWith("result")).hasSize(1);
        assertThat(heard).containsExactly("searching", "thinking");
    }

    @Test
    void translatesTheStopReasons() {
        api.stream(USER, idle("e1", "budget_reached"));
        assertThatThrownBy(this::run).isInstanceOfSatisfying(ChatException.class,
                ex -> assertThat(ex.getCode()).isEqualTo("CHAT_LIMIT_REACHED"));

        api.stream(USER, idle("e2", "retries_exhausted"));
        assertThatThrownBy(this::run).isInstanceOfSatisfying(ChatException.class,
                ex -> assertThat(ex.getCode()).isEqualTo("CHAT_UNAVAILABLE"));
        assertThat(api.calls).contains("interrupt");

        api.stream(USER, idle("e3", "refusal"));
        run();
        assertThat(heard).last().asString().startsWith("No puedo ayudar");
    }

    @Test
    void limitsTheToolCallsPerMessage() {
        var events = new ArrayList<Map<String, Object>>();
        events.add(USER);
        for (int i = 1; i <= 11; i++) {
            events.add(tool("t" + i));
        }
        events.add(idle("end", "end_turn"));
        api.streams.add(events);

        run();

        assertThat(api.calls).filteredOn(call -> call.contains("TOOL_LIMIT_REACHED")).hasSize(1);
    }

    @Test
    void interruptsAndFailsWhenTheTurnTakesTooLong() {
        api.hang = true;

        assertThatThrownBy(() -> run(Duration.ofMillis(100))).isInstanceOf(ChatException.class);

        // Primero se cierra el stream y el turno no termina hasta haber interrumpido
        assertThat(api.calls).containsSubsequence("close", "interrupt");
    }

    @Test
    void reportsAServiceFailureAsUnavailable() {
        assertThatThrownBy(this::run).isInstanceOf(ChatException.class);
    }

    private static final class FakeApi implements SessionApi {
        final List<String> calls = new java.util.concurrent.CopyOnWriteArrayList<>();
        final Deque<List<Map<String, Object>>> streams = new ArrayDeque<>();
        List<Map<String, Object>> history = List.of();
        boolean hang;
        int failedResults;
        Duration historyDelay = Duration.ZERO;
        private final CountDownLatch closed = new CountDownLatch(1);

        @SafeVarargs
        final void stream(Map<String, Object>... events) {
            streams.add(Arrays.asList(events));
        }

        @Override
        public String create() {
            return "s1";
        }

        @Override
        public EventStream stream(String sessionId) {
            calls.add("stream");
            var events = hang ? blocked() : streams.remove().iterator();
            return new EventStream() {
                @Override
                public Iterator<Map<String, Object>> events() {
                    return events;
                }

                @Override
                public void close() {
                    if (hang && closed.getCount() > 0) {
                        calls.add("close");
                        closed.countDown();
                    }
                }
            };
        }

        private Iterator<Map<String, Object>> blocked() {
            return new Iterator<>() {
                @Override
                public boolean hasNext() {
                    try {
                        closed.await();
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    }
                    return false;
                }

                @Override
                public Map<String, Object> next() {
                    throw new NoSuchElementException();
                }
            };
        }

        @Override
        public List<Map<String, Object>> history(String sessionId) {
            try {
                Thread.sleep(historyDelay);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            return history;
        }

        @Override
        public void sendMessage(String sessionId, String text) {
            calls.add("message:" + text);
        }

        @Override
        public void sendToolResult(String sessionId, String toolUseId, String content, boolean error) {
            if (failedResults-- > 0) {
                throw new IllegalStateException("sin red");
            }
            calls.add("result:" + toolUseId + ":" + content + ":" + error);
        }

        @Override
        public void interrupt(String sessionId) {
            calls.add("interrupt");
        }

        @Override
        public void delete(String sessionId) {
            calls.add("delete");
        }
    }
}
