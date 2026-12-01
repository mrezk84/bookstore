package com.example.books.exception;

public class EmailTakenException extends RuntimeException {
    public EmailTakenException() {
        super("El email ya está registrado");
    }
}
