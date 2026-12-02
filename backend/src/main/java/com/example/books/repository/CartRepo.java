package com.example.books.repository;

import com.example.books.model.Cart;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CartRepo extends JpaRepository<Cart, Long> {

    Optional<Cart> findByUserId(Long userId);

    /** Bloquea el carrito: serializa las operaciones de un mismo usuario (carrito y checkout). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cart c where c.userId = :userId")
    Optional<Cart> lockByUserId(@Param("userId") Long userId);

    /** Idempotente y seguro ante dos primeras peticiones simultáneas. */
    @Modifying
    @Query(value = "insert into carts (user_id) values (:userId) on conflict (user_id) do nothing",
            nativeQuery = true)
    void createIfAbsent(@Param("userId") Long userId);
}
