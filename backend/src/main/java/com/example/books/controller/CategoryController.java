package com.example.books.controller;

import com.example.books.model.Book;
import com.example.books.model.Category;
import com.example.books.service.BookService;
import com.example.books.service.CategoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/v1/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService service;

    @GetMapping()
    public ResponseEntity<List<Category>> getAllBooks(){
        List<Category> list=service.findAll();
        return ResponseEntity.ok(list);
    }


    @GetMapping("/{id}")
    public ResponseEntity<Category> getBook(@PathVariable("id") Long id){
        Category category = service.findById(id);
        return ResponseEntity.ok(category);
    }

    @PostMapping
    public ResponseEntity<Category> saveBook(@Valid @RequestBody Category category){
        Category newCategory= service.save(category);
        return  ResponseEntity.status(HttpStatus.CREATED).body(newCategory);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Category> updateBook(@PathVariable("id") Long id, @Valid @RequestBody Category category){
        Category newCategory= service.update(id,category);
        return  ResponseEntity.ok(newCategory);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteBook(@PathVariable("id") Long id){
      service.delete(id);
        return ResponseEntity.noContent().build();
    }
}