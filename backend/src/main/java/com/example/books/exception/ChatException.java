package com.example.books.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** Errores del chat con su estado HTTP y código estable. */
@Getter
public class ChatException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    private ChatException(HttpStatus status, String code, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.code = code;
    }

    public static ChatException unavailable(Throwable cause) {
        return new ChatException(HttpStatus.SERVICE_UNAVAILABLE, "CHAT_UNAVAILABLE",
                "El asistente no está disponible en este momento", cause);
    }

    public static ChatException unavailable() {
        return unavailable(null);
    }

    public static ChatException limitReached() {
        return new ChatException(HttpStatus.TOO_MANY_REQUESTS, "CHAT_LIMIT_REACHED",
                "Se alcanzó el límite del asistente", null);
    }

    public static ChatException rateLimited() {
        return new ChatException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED",
                "Demasiadas solicitudes; espera un momento", null);
    }

    public static ChatException busy() {
        return new ChatException(HttpStatus.CONFLICT, "CONFLICT",
                "Ya hay un mensaje en curso en esta conversación", null);
    }
}
