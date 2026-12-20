package com.studentmarketplace.utilities;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class PasswordLengthTest {
    @Test void usesUtf8BytesForPasswordLimit() {
        String password = "ệ".repeat(24);
        assertDoesNotThrow(() -> ValidationUtil.requirePassword(password));
        var error = assertThrows(IllegalArgumentException.class,
                () -> ValidationUtil.requirePassword(password + "a"));
        assertEquals("Mật khẩu quá dài.", error.getMessage());
    }
}
