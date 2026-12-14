package repositories;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class DatabaseConnection {
    private DatabaseConnection() {}

    public static Connection getConnection() throws SQLException {
        String url = requireEnvironmentValue("DB_URL");
        String username = requireEnvironmentValue("DB_USER");
        String password = requireEnvironmentValue("DB_PASSWORD");

        return DriverManager.getConnection(url, username, password);
    }

    private static String requireEnvironmentValue(String name) throws SQLException {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new SQLException("Thiếu biến môi trường " + name + " cho kết nối MySQL.");
        }
        return value;
    }
}