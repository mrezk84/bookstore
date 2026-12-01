package com.example.books.service.impl;

import com.example.books.model.Book;
import com.example.books.model.Category;
import com.example.books.repository.BookRepo;

import com.example.books.service.BookService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BookServiceImpl implements BookService {

    private final BookRepo repo;
    //private String text;

    @Override
    public Book save(Book book) {
        return repo.save(book);
    }

    @Override
    public Book update(Integer id, Book book) {
        book.setIdBook(id);
        return repo.save(book);
    }

    @Override
    public List<Book> findAll() {
        return repo.findAll();
    }

    @Override
    public Book findById(Integer id) {
        return repo.findById(id).orElse(new Book(999, "DEFAULT",new Category(999, "NO CATEGORY"),false));
    }

    @Override
    public void delete(Integer id) {
        repo.deleteById(id);
    }

}