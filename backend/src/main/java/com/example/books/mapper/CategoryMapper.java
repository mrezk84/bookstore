package com.example.books.mapper;

import com.example.books.dto.CategoryResponse;
import com.example.books.model.Category;

public final class CategoryMapper {

    private CategoryMapper() {
    }

    public static CategoryResponse toResponse(Category category) {
        return new CategoryResponse(category.getId(), category.getName());
    }
}
