package com.example.books.repository;

import com.example.books.model.ChatSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface ChatSessionRepo extends JpaRepository<ChatSession, UUID> {

    /** Reserva atómica de un mensaje: devuelve 0 si la conversación llegó al máximo. */
    @Transactional
    @Modifying
    @Query("update ChatSession s set s.messageCount = s.messageCount + 1, s.lastMessageAt = :now "
            + "where s.id = :id and s.messageCount < :max")
    int reserveMessage(@Param("id") UUID id, @Param("max") int max, @Param("now") Instant now);

    /** Deja la conversación sin mensajes disponibles. */
    @Transactional
    @Modifying
    @Query("update ChatSession s set s.messageCount = :max where s.id = :id")
    int exhaust(@Param("id") UUID id, @Param("max") int max);

    /** Cierra la conversación y la marca para que la próxima limpieza la borre. */
    @Transactional
    @Modifying
    @Query("update ChatSession s set s.messageCount = :max, s.lastMessageAt = :past where s.id = :id")
    int markForDeletion(@Param("id") UUID id, @Param("max") int max, @Param("past") Instant past);

    List<ChatSession> findByLastMessageAtBefore(Instant limit);
}
