package com.example.books.controller;

import com.example.books.dto.BookQuery;
import com.example.books.dto.BookResponse;
import com.example.books.dto.BookSummaryResponse;
import com.example.books.dto.PageResponse;
import com.example.books.service.BookService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Catálogo público. */
@RestController
@RequestMapping("/api/v1/books")
@RequiredArgsConstructor
public class BookController {

    private final BookService service;

    @GetMapping
    public PageResponse<BookSummaryResponse> search(@Valid BookQuery query) {
        return service.search(query);
    }

    @GetMapping("/{id}")
    public BookResponse findById(@PathVariable("id") Long id) {
        return service.findPublished(id);
    }
}
