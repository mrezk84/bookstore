package com.example.books.exception;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

/** Reconoce qué restricción de la base provocó un error de integridad, para responder con un código estable. */
public final class ConstraintViolations {

    private ConstraintViolations() {
    }

    /** {@code true} si la causa es la restricción indicada (el nombre puede venir calificado con el esquema). */
    public static boolean violates(DataIntegrityViolationException ex, String constraint) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation
                    && violation.getConstraintName() != null
                    && violation.getConstraintName().toLowerCase().endsWith(constraint)) {
                return true;
            }
        }
        return false;
    }
}
