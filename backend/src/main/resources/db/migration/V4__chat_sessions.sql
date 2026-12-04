-- El contenido de los mensajes no se guarda aquí
CREATE TABLE chat_sessions (
    id               UUID PRIMARY KEY,
    user_id          BIGINT       REFERENCES users (id),
    token_hash       VARCHAR(64)  NOT NULL,
    agent_session_id VARCHAR(100) NOT NULL,
    message_count    INTEGER      NOT NULL DEFAULT 0 CHECK (message_count >= 0),
    created_at       TIMESTAMPTZ  NOT NULL,
    last_message_at  TIMESTAMPTZ  NOT NULL
);

CREATE INDEX ix_chat_sessions_last_message ON chat_sessions (last_message_at);
