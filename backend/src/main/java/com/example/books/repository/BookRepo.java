package com.example.books.repository;

import com.example.books.model.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface BookRepo extends JpaRepository<Book, Long>, JpaSpecificationExecutor<Book> {

    /** La categoría se carga en la misma consulta para evitar N+1. */
    @Override
    @EntityGraph(attributePaths = "category")
    Page<Book> findAll(Specification<Book> spec, Pageable pageable);

    @EntityGraph(attributePaths = "category")
    Optional<Book> findByIdAndEnabledTrue(Long id);
}
