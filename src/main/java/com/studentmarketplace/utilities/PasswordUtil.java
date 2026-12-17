package com.studentmarketplace.utilities;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import org.mindrot.jbcrypt.BCrypt;

public class PasswordUtil {
    private static final int MAX_PASSWORD_BYTES = 72;
    private static final Pattern BCRYPT_HASH = Pattern.compile("\\$2a\\$(?:0[4-9]|[12][0-9]|30)\\$[./A-Za-z0-9]{53}");

    private PasswordUtil() {
    }

    public static String hashPassword(String password) {
        if (password == null) {
            throw new IllegalArgumentException("Mật khẩu không được là null.");
        }
        requireBcryptLength(password);
        return BCrypt.hashpw(password, BCrypt.gensalt());
    }

    public static boolean verifyPassword(String password, String passwordHash) {
        if (password == null || passwordHash == null || exceedsBcryptLimit(password)) {
            return false;
        }
        return BCRYPT_HASH.matcher(passwordHash).matches() && BCrypt.checkpw(password, passwordHash);
    }

    static void requireBcryptLength(String password) {
        if (exceedsBcryptLimit(password)) {
            throw new IllegalArgumentException("Mật khẩu không được vượt quá " + MAX_PASSWORD_BYTES + " byte UTF-8.");
        }
    }

    private static boolean exceedsBcryptLimit(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES;
    }
}
