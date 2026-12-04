package com.example.books.exception;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.List;
import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(BadCredentialsException.class)
    ProblemDetail badCredentials() {
        return problem(HttpStatus.UNAUTHORIZED, "Email o contraseña incorrectos", "INVALID_CREDENTIALS");
    }

    @ExceptionHandler(AuthenticationException.class)
    ProblemDetail unauthenticated() {
        return problem(HttpStatus.UNAUTHORIZED, "Se requiere un token válido", "UNAUTHORIZED");
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail forbidden() {
        return problem(HttpStatus.FORBIDDEN, "No tienes permiso para esta operación", "FORBIDDEN");
    }

    @ExceptionHandler(EmailTakenException.class)
    ProblemDetail emailTaken(EmailTakenException ex) {
        return problem(HttpStatus.CONFLICT, ex.getMessage(), "EMAIL_TAKEN");
    }

    /** El tipo va fijo: el cliente del chat pide {@code text/event-stream} y la negociación fallaría. */
    @ExceptionHandler(ChatException.class)
    ResponseEntity<ProblemDetail> chat(ChatException ex) {
        return ResponseEntity.status(ex.getStatus())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem(ex.getStatus(), ex.getMessage(), ex.getCode()));
    }

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, ex.getMessage(), "NOT_FOUND");
    }

    @ExceptionHandler(ConflictException.class)
    ProblemDetail conflict(ConflictException ex) {
        ProblemDetail body = problem(HttpStatus.CONFLICT, ex.getMessage(), ex.getCode());
        ex.getDetails().forEach(body::setProperty);
        return body;
    }

    @ExceptionHandler(InvalidReferenceException.class)
    ProblemDetail invalidReference(InvalidReferenceException ex) {
        ProblemDetail body = problem(HttpStatus.BAD_REQUEST, "Datos inválidos", "VALIDATION_ERROR");
        body.setProperty("errors", List.of(Map.of("field", ex.getField(), "message", ex.getMessage())));
        return body;
    }

    /** No se expone el mensaje de la base de datos. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail dataIntegrity() {
        return problem(HttpStatus.CONFLICT, "La operación entra en conflicto con los datos existentes", "CONFLICT");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail body = problem(HttpStatus.BAD_REQUEST, "Datos inválidos", "VALIDATION_ERROR");
        body.setProperty("errors", ex.getBindingResult().getFieldErrors().stream()
                .map(e -> Map.of("field", e.getField(), "message",
                        // El mensaje de un error de conversión revela clases internas
                        e.isBindingFailure() ? "valor inválido" : String.valueOf(e.getDefaultMessage())))
                .toList());
        return handleExceptionInternal(ex, body, headers, HttpStatus.BAD_REQUEST, request);
    }

    private static ProblemDetail problem(HttpStatus status, String detail, String code) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty("code", code);
        return problem;
    }
}
