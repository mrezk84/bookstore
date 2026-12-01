package com.example.books.dto;

public record AuthResponse(String accessToken, String tokenType, long expiresIn, UserResponse user) {
}
