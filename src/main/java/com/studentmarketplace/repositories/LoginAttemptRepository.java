package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;

public class LoginAttemptRepository {
    public record Counter(String key, LocalDateTime start, int failures, LocalDateTime until) {}

    public Counter lock(Connection connection, String key) throws SQLException {
        try (var insert = connection.prepareStatement("""
                INSERT INTO login_attempt(attempt_key) VALUES (?)
                ON DUPLICATE KEY UPDATE attempt_key = attempt_key
                """)) {
            insert.setString(1, key);
            insert.executeUpdate();
        }
        try (var select = connection.prepareStatement("SELECT * FROM login_attempt WHERE attempt_key=? FOR UPDATE")) {
            select.setString(1, key);
            try (var row = select.executeQuery()) {
                if (!row.next()) throw new SQLException("Missing login counter");
                return new Counter(key, row.getObject("started_at", LocalDateTime.class),
                        row.getInt("failures"), row.getObject("blocked_until", LocalDateTime.class));
            }
        }
    }

    public void fail(Connection connection, Counter counter, LocalDateTime now, int window, int limit, int block)
            throws SQLException {
        boolean reset = counter.until() != null || !now.isBefore(counter.start().plusSeconds(window));
        int failures = reset ? 1 : counter.failures() + 1;
        try (var update = connection.prepareStatement("""
                UPDATE login_attempt SET started_at=?, failures=?, blocked_until=? WHERE attempt_key=?
                """)) {
            update.setObject(1, reset ? now : counter.start());
            update.setInt(2, failures);
            update.setObject(3, failures >= limit ? now.plusSeconds(block) : null);
            update.setString(4, counter.key());
            update.executeUpdate();
        }
    }

    public void clear(Connection connection, Counter account) throws SQLException {
        try (var delete = connection.prepareStatement("DELETE FROM login_attempt WHERE attempt_key=?")) {
            delete.setString(1, account.key());
            delete.executeUpdate();
        }
    }
}
