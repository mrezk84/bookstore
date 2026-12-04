package com.example.books.chat;

import java.util.Map;

/** Frontera con el servicio de IA. Los fallos se informan con {@code ChatException}. */
public interface ChatAgentGateway {

    /** Crea una sesión con el presupuesto configurado y devuelve su id. */
    String createSession();

    /** Envía un mensaje y bloquea hasta que el asistente termina de responder. */
    void runTurn(String sessionId, String text, ToolHandler tools, Listener listener);

    /** No falla si la sesión ya no existe. */
    void deleteSession(String sessionId);

    @FunctionalInterface
    interface ToolHandler {
        ToolResult execute(String name, Map<String, Object> input);
    }

    record ToolResult(String content, boolean error) {
    }

    interface Listener {
        /** El asistente está consultando la tienda. */
        void searching();

        void thinking();

        void message(String text);
    }
}
