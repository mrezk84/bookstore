package com.example.books.repository;

import com.example.books.model.Category;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepo extends JpaRepository<Category, Integer> {
    //Book getBookById(int id);
}
