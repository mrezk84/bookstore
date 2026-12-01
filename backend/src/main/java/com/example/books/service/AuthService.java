package com.example.books.service;

import com.example.books.dto.AuthResponse;
import com.example.books.dto.LoginRequest;
import com.example.books.dto.RegisterRequest;
import com.example.books.dto.UserResponse;
import com.example.books.exception.EmailTakenException;
import com.example.books.model.Role;
import com.example.books.model.User;
import com.example.books.repository.UserRepository;
import com.example.books.security.TokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final TokenService tokenService;

    public UserResponse register(RegisterRequest request) {
        String email = User.normalizeEmail(request.email());
        if (users.existsByEmail(email)) {
            throw new EmailTakenException();
        }
        // El registro público siempre crea clientes
        User user = new User(email, passwordEncoder.encode(request.password()),
                request.fullName().strip(), Role.CUSTOMER);
        return UserResponse.from(users.save(user));
    }

    public AuthResponse login(LoginRequest request) {
        String email = User.normalizeEmail(request.email());
        authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(email, request.password()));
        User user = users.findByEmail(email).orElseThrow();
        return new AuthResponse(tokenService.createToken(user), "Bearer",
                tokenService.expiration().toSeconds(), UserResponse.from(user));
    }
}
