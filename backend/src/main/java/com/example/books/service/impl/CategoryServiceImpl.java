package com.example.books.service.impl;

import com.example.books.exception.NotFoundException;
import com.example.books.model.Category;
import com.example.books.repository.CategoryRepo;
import com.example.books.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private final CategoryRepo repo;

    @Override
    @Transactional
    public Category save(Category category) {
        // El id lo genera la base de datos
        category.setId(null);
        return repo.save(category);
    }

    @Override
    @Transactional
    public Category update(Long id, Category category) {
        findById(id);
        category.setId(id);
        return repo.save(category);
    }

    @Override
    public List<Category> findAll() {
        return repo.findAll();
    }

    @Override
    public Category findById(Long id) {
        return repo.findById(id).orElseThrow(() -> new NotFoundException("Categoría no encontrada"));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        repo.delete(findById(id));
    }
}
