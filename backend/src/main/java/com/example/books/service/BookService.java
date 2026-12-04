package com.example.books.service;

import java.math.BigDecimal;
import java.util.List;

import com.example.books.dto.AdminBookQuery;
import com.example.books.dto.BookQuery;
import com.example.books.dto.BookRequest;
import com.example.books.dto.BookResponse;
import com.example.books.dto.BookSummaryResponse;
import com.example.books.dto.PageResponse;

public interface BookService {

    /** Solo libros habilitados. */
    PageResponse<BookSummaryResponse> search(BookQuery query);

    /** Libros habilitados ordenados por título, para el asistente. */
    List<BookSummaryResponse> recommend(String text, Long categoryId, BigDecimal maxPrice, int limit);

    /** Falla con 404 si el libro no existe o está deshabilitado. */
    BookResponse findPublished(Long id);

    /** Incluye los deshabilitados. */
    PageResponse<BookResponse> searchAll(AdminBookQuery query);

    /** Incluye los deshabilitados; falla con 404 si no existe. */
    BookResponse findById(Long id);

    /** El stock inicial es obligatorio; falla con 409 ISBN_TAKEN si el ISBN ya existe. */
    BookResponse create(BookRequest request);

    /** No acepta stock (400); si {@code enabled} es nulo conserva el valor actual. */
    BookResponse update(Long id, BookRequest request);

    /** "Eliminar" deshabilita el libro para preservar el historial; es idempotente. */
    void disable(Long id);

    /** Suma {@code delta} al stock de forma atómica; falla con 409 si el resultado sería negativo. */
    BookResponse adjustStock(Long id, int delta);
}
