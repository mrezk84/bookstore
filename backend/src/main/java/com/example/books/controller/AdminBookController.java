package com.example.books.controller;

import com.example.books.dto.AdminBookQuery;
import com.example.books.dto.BookRequest;
import com.example.books.dto.BookResponse;
import com.example.books.dto.PageResponse;
import com.example.books.dto.StockAdjustmentRequest;
import com.example.books.service.BookService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Gestión de libros (solo ADMIN): RF-11 y RF-13. */
@RestController
@RequestMapping("/api/v1/admin/books")
@RequiredArgsConstructor
public class AdminBookController {

    private final BookService service;

    @GetMapping
    public PageResponse<BookResponse> list(@Valid AdminBookQuery query) {
        return service.searchAll(query);
    }

    @GetMapping("/{id}")
    public BookResponse get(@PathVariable("id") Long id) {
        return service.findById(id);
    }

    @PostMapping
    public ResponseEntity<BookResponse> create(@Valid @RequestBody BookRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @PutMapping("/{id}")
    public BookResponse update(@PathVariable("id") Long id, @Valid @RequestBody BookRequest request) {
        return service.update(id, request);
    }

    /** No borra: deshabilita el libro para conservar el historial de pedidos. */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> disable(@PathVariable("id") Long id) {
        service.disable(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/stock")
    public BookResponse adjustStock(@PathVariable("id") Long id, @Valid @RequestBody StockAdjustmentRequest request) {
        return service.adjustStock(id, request.delta());
    }
}
