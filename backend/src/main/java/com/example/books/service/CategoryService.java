package com.example.books.service;

import com.example.books.dto.CategoryRequest;
import com.example.books.dto.CategoryResponse;

import java.util.List;

public interface CategoryService {

    /** Ordenadas por nombre. */
    List<CategoryResponse> findAll();

    CategoryResponse create(CategoryRequest request);

    CategoryResponse update(Long id, CategoryRequest request);

    void delete(Long id);
}
