package com.example.books.service;

import com.example.books.model.Book;

import java.util.List;

public interface BookService {

    //Book validAndReturn(int id);

    Book save(Book book);
    Book update(Integer id, Book book);
    List<Book> findAll();
    Book findById(Integer id);
    void  delete(Integer id);
}
