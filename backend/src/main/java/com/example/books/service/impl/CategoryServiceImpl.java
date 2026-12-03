package com.example.books.service.impl;

import com.example.books.dto.CategoryRequest;
import com.example.books.dto.CategoryResponse;
import com.example.books.exception.ConflictException;
import com.example.books.exception.ConstraintViolations;
import com.example.books.exception.NotFoundException;
import com.example.books.mapper.CategoryMapper;
import com.example.books.model.Category;
import com.example.books.repository.CategoryRepo;
import com.example.books.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryServiceImpl implements CategoryService {

    private final CategoryRepo repo;

    @Override
    public List<CategoryResponse> findAll() {
        return repo.findAll(Sort.by("name")).stream().map(CategoryMapper::toResponse).toList();
    }

    @Override
    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        Category category = new Category(null, request.name().strip());
        return CategoryMapper.toResponse(save(category));
    }

    @Override
    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request) {
        Category category = existingCategory(id);
        category.setName(request.name().strip());
        return CategoryMapper.toResponse(save(category));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        repo.delete(existingCategory(id));
        try {
            repo.flush();
        } catch (DataIntegrityViolationException ex) {
            if (ConstraintViolations.violates(ex, "books_category_id_fkey")) {
                throw new ConflictException("CATEGORY_IN_USE", "La categoría tiene libros asociados");
            }
            throw ex;
        }
    }

    private Category save(Category category) {
        try {
            return repo.saveAndFlush(category);
        } catch (DataIntegrityViolationException ex) {
            if (ConstraintViolations.violates(ex, "ux_categories_name")) {
                throw new ConflictException("CATEGORY_NAME_TAKEN", "Ya existe una categoría con ese nombre");
            }
            throw ex;
        }
    }

    private Category existingCategory(Long id) {
        return repo.findById(id).orElseThrow(() -> new NotFoundException("Categoría no encontrada"));
    }
}
