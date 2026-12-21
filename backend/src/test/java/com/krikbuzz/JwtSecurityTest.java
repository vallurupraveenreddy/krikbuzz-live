package com.krikbuzz;

import com.krikbuzz.security.JwtService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtSecurityTest {

    private static final String SECRET =
            "test-only-secret-not-for-production-123456789";

    @Test
    void rejectsWeakSecret() {
        assertThrows(IllegalArgumentException.class,
                () -> new JwtService("short-secret", 720));
    }

    @Test
    void rejectsDefaultSecret() {
        assertThrows(IllegalArgumentException.class,
                () -> new JwtService(
                    "change-me-change-me-change-me-change-me-32b", 720));
    }

    @Test
    void validatesTokenLifetime() {
        assertThrows(IllegalArgumentException.class,
                () -> new JwtService(SECRET, 0));

        assertThrows(IllegalArgumentException.class,
                () -> new JwtService(SECRET, 1441));

        assertDoesNotThrow(
                () -> new JwtService(SECRET, 720));
    }
}
