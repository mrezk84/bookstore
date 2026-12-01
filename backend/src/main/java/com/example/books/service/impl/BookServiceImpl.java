package com.example.books.service.impl;

import com.example.books.dto.BookQuery;
import com.example.books.dto.BookRequest;
import com.example.books.dto.BookResponse;
import com.example.books.dto.BookSummaryResponse;
import com.example.books.dto.PageResponse;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    public BookResponse findPublished(Long id) {
        return repo.findByIdAndEnabledTrue(id)
                .map(BookMapper::toResponse)
                .orElseThrow(BookServiceImpl::notFound);
    }

    @Override
    @Transactional
    public BookResponse create(BookRequest request) {
        Book book = new Book();
        BookMapper.apply(request, existingCategory(request.categoryId()), book);
        return BookMapper.toResponse(repo.saveAndFlush(book));
    }

    @Override
    @Transactional
    public BookResponse update(Long id, BookRequest request) {
        Book book = existingBook(id);
        BookMapper.apply(request, existingCategory(request.categoryId()), book);
        return BookMapper.toResponse(repo.saveAndFlush(book));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        repo.delete(existingBook(id));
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
