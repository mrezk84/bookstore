package com.example.books.validation;

import java.nio.charset.StandardCharsets;

public final class PasswordRules {

    public static final int MIN_LENGTH = 8;
    /** BCrypt solo admite 72 bytes. */
    public static final int MAX_BYTES = 72;

    private PasswordRules() {
    }

    public static boolean fitsBcrypt(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }

    public static boolean isValid(String password) {
        return password.length() >= MIN_LENGTH && fitsBcrypt(password);
    }
}
