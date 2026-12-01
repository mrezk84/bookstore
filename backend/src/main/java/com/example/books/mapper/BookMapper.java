package com.example.books.mapper;

import com.example.books.dto.BookRequest;
import com.example.books.dto.BookResponse;
import com.example.books.dto.BookSummaryResponse;
import com.example.books.model.Book;
import com.example.books.model.Category;

public final class BookMapper {

    private BookMapper() {
    }

    public static BookSummaryResponse toSummary(Book book) {
        return new BookSummaryResponse(book.getId(), book.getTitle(), book.getAuthor(), book.getPrice(),
                book.getCoverUrl(), book.getStock() > 0, CategoryMapper.toResponse(book.getCategory()));
    }

    public static BookResponse toResponse(Book book) {
        return new BookResponse(book.getId(), book.getTitle(), book.getAuthor(), book.getPrice(),
                book.getCoverUrl(), book.getStock() > 0, CategoryMapper.toResponse(book.getCategory()),
                book.getIsbn(), book.getDescription(), book.getStock(), book.isEnabled());
    }

    public static void apply(BookRequest request, Category category, Book book) {
        book.setIsbn(request.isbn());
        book.setTitle(request.title().strip());
        book.setAuthor(request.author().strip());
        book.setDescription(request.description());
        book.setPrice(request.price());
        book.setStock(request.stock());
        book.setCoverUrl(request.coverUrl());
        book.setCategory(category);
        if (request.enabled() != null) {
            book.setEnabled(request.enabled());
        }
    }
}
