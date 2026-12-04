package com.example.books.chat;

import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Operaciones mínimas sobre las sesiones del agente. Los eventos llegan como su JSON ya decodificado. */
interface SessionApi {

    String create();

    EventStream stream(String sessionId);

    List<Map<String, Object>> history(String sessionId);

    void sendMessage(String sessionId, String text);

    void sendToolResult(String sessionId, String toolUseId, String content, boolean error);

    void interrupt(String sessionId);

    void delete(String sessionId);

    interface EventStream extends AutoCloseable {
        Iterator<Map<String, Object>> events();

        @Override
        void close();
    }
}
