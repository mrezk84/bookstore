package com.example.books.service;

import com.example.books.model.Book;

import java.util.List;

public interface BookService {

    //Book validAndReturn(int id);

    Book save(Book book);
    Book update(Long id, Book book);
    List<Book> findAll();
    Book findById(Long id);
    void  delete(Long id);
}
