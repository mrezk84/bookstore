package com.example.books.service.impl;

import com.example.books.model.Category;
import com.example.books.repository.CategoryRepo;
import com.example.books.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private final CategoryRepo repo;
    //private String text;

    @Override
    public Category save(Category category) {
        return repo.save(category);
    }

    @Override
    public Category update(Integer id, Category category){
        category.setIdCategory(id);
        return repo.save(category);
    }

    @Override
    public List<Category> findAll() {
        return repo.findAll();
    }

    @Override
    public Category findById(Integer id) {
        return repo.findById(id).orElse(new Category(999, "NO CATEGORY"));
    }

    @Override
    public void delete(Integer id) {
        repo.deleteById(id);
    }

}