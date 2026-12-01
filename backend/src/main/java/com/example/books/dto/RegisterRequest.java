package com.example.books.dto;

import com.example.books.validation.BcryptCompatible;
import com.example.books.validation.PasswordRules;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = PasswordRules.MIN_LENGTH) @BcryptCompatible String password,
        @NotBlank @Size(max = 100) String fullName) {

    @Override
    public String toString() {
        return "RegisterRequest[email=%s]".formatted(email);
    }
}
