package com.example.books.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

/** Conversación con el asistente. {@code userId} nulo significa anónima. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "chat_sessions")
public class ChatSession {

    @Id
    private UUID id;

    @Column(name = "user_id", updatable = false)
    private Long userId;

    @Column(name = "token_hash", nullable = false, updatable = false, length = 64)
    private String tokenHash;

    @Column(name = "agent_session_id", nullable = false, updatable = false, length = 100)
    private String agentSessionId;

    @Column(name = "message_count", nullable = false, insertable = false, updatable = false)
    private int messageCount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "last_message_at", nullable = false, updatable = false)
    private Instant lastMessageAt;

    public ChatSession(Long userId, String tokenHash, String agentSessionId) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.tokenHash = tokenHash;
        this.agentSessionId = agentSessionId;
        this.createdAt = Instant.now();
        this.lastMessageAt = createdAt;
    }
}
