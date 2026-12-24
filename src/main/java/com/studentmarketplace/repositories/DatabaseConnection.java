package com.studentmarketplace.repositories;

import java.sql.Connection;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.SQLException;

public final class DatabaseConnection {
    private static final String DEFAULT_URL =
            "jdbc:postgresql://localhost:5432/marketplace";
    private static final String DEFAULT_USERNAME = "postgres";
    private static final String DEFAULT_PASSWORD = "";

    private DatabaseConnection() {}

    public static void validateProduction() {
        for (String name : java.util.List.of("DB_URL", "DB_USER", "DB_PASSWORD")) {
            if (System.getenv(name) == null || System.getenv(name).isBlank()) {
                throw new IllegalStateException(name);
            }
        }
        String user = System.getenv("DB_USER").strip();
        if ("postgres".equalsIgnoreCase(user) || "avnadmin".equalsIgnoreCase(user)) {
            throw new IllegalStateException("DB_USER");
        }
    }

    private static final class Pool {
        static final HikariDataSource SOURCE = create();

        private static HikariDataSource create() {
            var source = new HikariDataSource();
            source.setJdbcUrl(getEnvironmentValue("DB_URL", DEFAULT_URL));
            source.setUsername(getEnvironmentValue("DB_USER", DEFAULT_USERNAME));
            source.setPassword(System.getenv().getOrDefault("DB_PASSWORD", DEFAULT_PASSWORD));
            source.setMaximumPoolSize(Integer.parseInt(getEnvironmentValue("DB_POOL_SIZE", "4")));
            source.setMinimumIdle(0);
            Runtime.getRuntime().addShutdownHook(new Thread(source::close));
            return source;
        }
    }

    public static Connection getConnection() throws SQLException {
        return Pool.SOURCE.getConnection();
    }

    private static String getEnvironmentValue(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.trim().isEmpty() ? defaultValue : value;
    }
}