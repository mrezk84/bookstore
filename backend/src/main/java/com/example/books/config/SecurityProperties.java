package com.example.books.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

@ConfigurationProperties("app.security")
public record SecurityProperties(
        String jwtSecret,
        Duration jwtExpiration,
        List<String> corsAllowedOrigins,
        String adminEmail,
        String adminPassword) {

    /** Evita que los secretos terminen en logs. */
    @Override
    public String toString() {
        return "SecurityProperties[jwtExpiration=%s, corsAllowedOrigins=%s]"
                .formatted(jwtExpiration, corsAllowedOrigins);
    }
}
