package com.example.books.security;

import org.springframework.security.oauth2.jwt.Jwt;

/** La identidad sale siempre del token verificado (claim {@code sub}), nunca de la petición. */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static Long id(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
