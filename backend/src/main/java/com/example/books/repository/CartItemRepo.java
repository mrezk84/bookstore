package com.example.books.repository;

import com.example.books.model.CartItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CartItemRepo extends JpaRepository<CartItem, Long> {

    /** El libro se carga en la misma consulta para evitar N+1. */
    @EntityGraph(attributePaths = "book")
    List<CartItem> findByCartIdOrderById(Long cartId);

    @EntityGraph(attributePaths = "book")
    Optional<CartItem> findByCartIdAndBookId(Long cartId, Long bookId);
}
