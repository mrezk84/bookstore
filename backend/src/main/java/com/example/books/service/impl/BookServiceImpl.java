package com.example.books.service.impl;

import com.example.books.dto.AdminBookQuery;
import com.example.books.dto.BookQuery;
import com.example.books.dto.BookRequest;
import com.example.books.dto.BookResponse;
import com.example.books.dto.BookSummaryResponse;
import com.example.books.dto.PageResponse;
import com.example.books.exception.ConflictException;
import com.example.books.exception.ConstraintViolations;
import com.example.books.exception.InvalidReferenceException;
import com.example.books.exception.NotFoundException;
import com.example.books.mapper.BookMapper;
import com.example.books.model.Book;
import com.example.books.model.Category;
import com.example.books.repository.BookRepo;
import com.example.books.repository.BookSpecifications;
import com.example.books.repository.CategoryRepo;
import com.example.books.service.BookService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BookServiceImpl implements BookService {

    private final BookRepo repo;
    private final CategoryRepo categories;

    @Override
    public PageResponse<BookSummaryResponse> search(BookQuery query) {
        var spec = BookSpecifications.publicCatalog(query.q(), query.categoryId());
        return PageResponse.from(repo.findAll(spec, query.pageable()).map(BookMapper::toSummary));
    }

    @Override
    public List<BookSummaryResponse> recommend(String text, Long categoryId, BigDecimal maxPrice, int limit) {
        var spec = BookSpecifications.publicCatalog(text, categoryId, maxPrice);
        var page = PageRequest.of(0, limit, Sort.by("title").and(Sort.by("id")));
        return repo.findAll(spec, page).map(BookMapper::toSummary).getContent();
    }

    @Override
    public BookResponse findPublished(Long id) {
        return repo.findByIdAndEnabledTrue(id)
                .map(BookMapper::toResponse)
                .orElseThrow(BookServiceImpl::notFound);
    }

    @Override
    public PageResponse<BookResponse> searchAll(AdminBookQuery query) {
        var spec = BookSpecifications.admin(query.q(), query.categoryId(), query.enabled());
        return PageResponse.from(repo.findAll(spec, query.pageable()).map(BookMapper::toResponse));
    }

    @Override
    public BookResponse findById(Long id) {
        return repo.findWithCategoryById(id).map(BookMapper::toResponse).orElseThrow(BookServiceImpl::notFound);
    }

    @Override
    @Transactional
    public BookResponse create(BookRequest request) {
        if (request.stock() == null) {
            throw new InvalidReferenceException("stock", "es obligatorio al crear un libro");
        }
        Book book = new Book();
        BookMapper.apply(request, existingCategory(request.categoryId()), book);
        book.setStock(request.stock());
        return BookMapper.toResponse(save(book));
    }

    @Override
    @Transactional
    public BookResponse update(Long id, BookRequest request) {
        if (request.stock() != null) {
            throw new InvalidReferenceException("stock",
                    "no se modifica al editar; usa PATCH /admin/books/{id}/stock");
        }
        Book book = existingBook(id);
        BookMapper.apply(request, existingCategory(request.categoryId()), book);
        return BookMapper.toResponse(save(book));
    }

    @Override
    @Transactional
    public void disable(Long id) {
        existingBook(id).setEnabled(false);
    }

    @Override
    @Transactional
    public BookResponse adjustStock(Long id, int delta) {
        if (repo.adjustStock(id, delta, Instant.now()) == 0) {
            // Ninguna fila cambió: el libro no existe o el resultado habría sido negativo
            var info = repo.findStockInfo(id).orElseThrow(BookServiceImpl::notFound);
            throw new ConflictException("INSUFFICIENT_STOCK", "El stock no puede quedar negativo",
                    Map.of("bookId", id, "availableStock", info.stock()));
        }
        return findById(id);
    }

    private Book save(Book book) {
        try {
            return repo.saveAndFlush(book);
        } catch (DataIntegrityViolationException ex) {
            if (ConstraintViolations.violates(ex, "books_isbn_key")) {
                throw new ConflictException("ISBN_TAKEN", "Ya existe un libro con ese ISBN");
            }
            throw ex;
        }
    }

    private Book existingBook(Long id) {
        return repo.findById(id).orElseThrow(BookServiceImpl::notFound);
    }

    private Category existingCategory(Long id) {
        return categories.findById(id)
                .orElseThrow(() -> new InvalidReferenceException("categoryId", "la categoría no existe"));
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Libro no encontrado");
    }
}
