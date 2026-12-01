package com.example.books.security;

import com.example.books.config.SecurityProperties;
import com.example.books.model.Role;
import com.example.books.model.User;
import com.example.books.repository.UserRepository;
import com.example.books.validation.PasswordRules;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** Crea el primer administrador a partir de ADMIN_EMAIL y ADMIN_PASSWORD. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminInitializer implements ApplicationRunner {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final SecurityProperties properties;

    @Override
    public void run(ApplicationArguments args) {
        if (users.existsByRole(Role.ADMIN)) {
            return;
        }
        if (!StringUtils.hasText(properties.adminEmail()) || !StringUtils.hasText(properties.adminPassword())) {
            log.warn("No hay administradores. Define ADMIN_EMAIL y ADMIN_PASSWORD para crear el primero.");
            return;
        }
        if (!PasswordRules.isValid(properties.adminPassword())) {
            throw new IllegalStateException("ADMIN_PASSWORD debe tener entre 8 y 72 caracteres (máximo 72 bytes)");
        }
        String email = User.normalizeEmail(properties.adminEmail());
        if (users.existsByEmail(email)) {
            // Nunca se eleva de rol una cuenta registrada por otra vía
            log.warn("ADMIN_EMAIL ya pertenece a una cuenta existente; no se creó ningún administrador.");
            return;
        }
        users.save(new User(email, passwordEncoder.encode(properties.adminPassword()), "Administrador", Role.ADMIN));
        log.info("Administrador inicial creado.");
    }
}
