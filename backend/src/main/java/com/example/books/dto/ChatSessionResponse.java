package com.example.books.dto;

import java.util.UUID;

/** {@code chatToken} solo se entrega al crear la conversación. */
public record ChatSessionResponse(UUID id, String chatToken) {
}
