package com.example.books.exception;

import lombok.Getter;

import java.util.Map;

/** Violación de una regla de negocio (HTTP 409) con un código estable y datos adicionales opcionales. */
@Getter
public class ConflictException extends RuntimeException {

    private final String code;
    private final Map<String, Object> details;

    public ConflictException(String code, String message) {
        this(code, message, Map.of());
    }

    public ConflictException(String code, String message, Map<String, Object> details) {
        super(message);
        this.code = code;
        this.details = details;
    }
}
