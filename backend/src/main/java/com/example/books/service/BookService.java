package com.example.books.service;

import com.example.books.dto.BookQuery;
import com.example.books.dto.BookRequest;
import com.example.books.dto.BookResponse;
import com.example.books.dto.BookSummaryResponse;
import com.example.books.dto.PageResponse;

public interface BookService {

    /** Solo libros habilitados. */
    PageResponse<BookSummaryResponse> search(BookQuery query);

    /** Falla con 404 si el libro no existe o está deshabilitado. */
    BookResponse findPublished(Long id);

    BookResponse create(BookRequest request);

    BookResponse update(Long id, BookRequest request);

    void delete(Long id);
}
