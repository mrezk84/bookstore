package com.example.books.exception;

import lombok.Getter;

/** Un campo del cuerpo apunta a un recurso que no existe. */
@Getter
public class InvalidReferenceException extends RuntimeException {

    private final String field;

    public InvalidReferenceException(String field, String message) {
        super(message);
        this.field = field;
    }
}
