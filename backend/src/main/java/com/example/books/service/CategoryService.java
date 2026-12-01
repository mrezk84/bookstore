package com.example.books.service;

import com.example.books.model.Category;

import java.util.List;

public interface CategoryService {

    //Category validAndReturn(int id);

    Category save(Category category);
    Category update(Long id, Category category);
    List<Category> findAll();
    Category findById(Long id);
    void  delete(Long id);
}
