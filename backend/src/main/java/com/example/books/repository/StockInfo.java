package com.example.books.repository;

/** Estado actual de un libro leído directamente de la base, sin pasar por la caché de Hibernate. */
public record StockInfo(int stock, boolean enabled) {
}
