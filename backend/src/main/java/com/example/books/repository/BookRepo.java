package com.example.books.repository;

import com.example.books.model.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface BookRepo extends JpaRepository<Book, Long>, JpaSpecificationExecutor<Book> {

    /** La categoría se carga en la misma consulta para evitar N+1. */
    @Override
    @EntityGraph(attributePaths = "category")
    Page<Book> findAll(Specification<Book> spec, Pageable pageable);

    @EntityGraph(attributePaths = "category")
    Optional<Book> findByIdAndEnabledTrue(Long id);

    @EntityGraph(attributePaths = "category")
    Optional<Book> findWithCategoryById(Long id);

    /**
     * Descuento atómico: no afecta ninguna fila si el libro está deshabilitado o no alcanza el stock.
     * Devuelve las filas afectadas (0 o 1).
     */
    @Modifying
    @Query("update Book b set b.stock = b.stock - :quantity, b.updatedAt = :now "
            + "where b.id = :id and b.enabled = true and b.stock >= :quantity")
    int decrementStock(@Param("id") Long id, @Param("quantity") int quantity, @Param("now") Instant now);

    @Modifying
    @Query("update Book b set b.stock = b.stock + :quantity, b.updatedAt = :now where b.id = :id")
    int incrementStock(@Param("id") Long id, @Param("quantity") int quantity, @Param("now") Instant now);

    /**
     * Ajuste relativo y atómico: no afecta ninguna fila si el libro no existe o si el resultado sería negativo.
     * Devuelve las filas afectadas (0 o 1).
     */
    @Modifying
    @Query("update Book b set b.stock = b.stock + :delta, b.updatedAt = :now "
            + "where b.id = :id and b.stock + :delta >= 0")
    int adjustStock(@Param("id") Long id, @Param("delta") int delta, @Param("now") Instant now);

    /** Lectura directa (consulta escalar): no devuelve la entidad guardada en la caché de la sesión. */
    @Query("select new com.example.books.repository.StockInfo(b.stock, b.enabled) from Book b where b.id = :id")
    Optional<StockInfo> findStockInfo(@Param("id") Long id);
}
