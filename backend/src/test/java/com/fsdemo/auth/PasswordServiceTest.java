package com.fsdemo.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordServiceTest {

    private final PasswordService passwords = new PasswordService();

    @Test
    void hashedPasswordMatchesRaw() {
        String hash = passwords.encode("123456");
        assertTrue(passwords.isHashed(hash));
        assertTrue(passwords.matches("123456", hash));
        assertFalse(passwords.matches("654321", hash));
    }

    @Test
    void legacyPlaintextMatchesThenCanBeDetected() {
        assertTrue(passwords.matches("123456", "123456"));
        assertFalse(passwords.isHashed("123456"));
    }

    @Test
    void flywayDemoHashMatches123456() {
        assertTrue(passwords.matches(
                "123456",
                "$2b$10$TZuJsf8Fh0DLj1KaJx/HXO/ZoEIaos/5MunWkXGvPOeNexOUVxYuq"));
    }

    @Test
    void requireStrongRejectsShortPassword() {
        assertThrows(IllegalArgumentException.class, () -> passwords.requireStrong("123456"));
        passwords.requireStrong("Abcdef12");
    }
}
