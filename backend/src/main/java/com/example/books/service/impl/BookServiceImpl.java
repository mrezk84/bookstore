package com.example.books.service.impl;

import com.example.books.exception.InvalidReferenceException;
import com.example.books.exception.NotFoundException;
import com.example.books.model.Book;
import com.example.books.model.Category;
import com.example.books.repository.BookRepo;
import com.example.books.repository.CategoryRepo;
import com.example.books.service.BookService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BookServiceImpl implements BookService {

    private final BookRepo repo;
    private final CategoryRepo categories;

    @Override
    @Transactional
    public Book save(Book book) {
        // El id lo genera la base de datos
        book.setId(null);
        book.setCategory(existingCategory(book.getCategory()));
        return repo.save(book);
    }

    @Override
    @Transactional
    public Book update(Long id, Book book) {
        Book current = findById(id);
        book.setId(id);
        book.setCreatedAt(current.getCreatedAt());
        book.setCategory(existingCategory(book.getCategory()));
        return repo.save(book);
    }

    @Override
    public List<Book> findAll() {
        return repo.findAll();
    }

    @Override
    public Book findById(Long id) {
        return repo.findById(id).orElseThrow(() -> new NotFoundException("Libro no encontrado"));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        repo.delete(findById(id));
    }

    private Category existingCategory(Category reference) {
        if (reference.getId() == null) {
            throw new InvalidReferenceException("category.id", "es obligatorio");
        }
        return categories.findById(reference.getId())
                .orElseThrow(() -> new InvalidReferenceException("category.id", "la categoría no existe"));
    }
}
