package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studentmarketplace.models.User;

public class UserRepository {
    public List<User> all() throws SQLException {
        String sql = "SELECT * FROM app_user";
        List<User> users = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                users.add(mapUser(resultSet));
            }
        }
        return users;
    }

    public Optional<User> findById(Long id) throws SQLException {
        String sql = "SELECT * FROM app_user WHERE user_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapUser(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<User> findByUsername(String username) throws SQLException {
        String sql = "SELECT * FROM app_user WHERE lower(username) = lower(?)";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapUser(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<User> findByEmail(String email) throws SQLException {
        String sql = "SELECT * FROM app_user WHERE lower(email) = lower(?)";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapUser(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public Long insert(User user) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return insert(connection, user);
        }
    }

    public Long insert(Connection connection, User user) throws SQLException {
        String sql = "INSERT INTO app_user (username, email, password_hash, role, status) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, user.getUsername());
            statement.setString(2, user.getEmail());
            statement.setString(3, user.getPasswordHash());
            statement.setString(4, user.getRole());
            statement.setString(5, "ACTIVE");
            int affectedRows = statement.executeUpdate();
            if (affectedRows == 0) {
                throw new SQLException("Tạo người dùng thất bại.");
            }
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                } else {
                    throw new SQLException("Tạo người dùng thất bại. Không nhận được ID.");
                }
            }
        }
    }

    public Optional<String> findStatusForUpdate(Connection connection, Long userId) throws SQLException {
        String sql = "SELECT status FROM app_user WHERE user_id = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(resultSet.getString("status")) : Optional.empty();
            }
        }
    }

    public int updatePasswordIfUnchanged(Long userId, String currentPasswordHash, String newPasswordHash)
            throws SQLException {
        String sql = """
                UPDATE app_user SET password_hash = ?
                WHERE user_id = ? AND status = 'ACTIVE'
                  AND password_hash = ?
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, newPasswordHash);
            statement.setLong(2, userId);
            statement.setString(3, currentPasswordHash);
            return statement.executeUpdate();
        }
    }

    public int delete(Connection connection, Long userId) throws SQLException {
        String sql = "DELETE FROM app_user WHERE user_id = ? AND status = 'DISABLED'";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            return statement.executeUpdate();
        }
    }

    public record Identity(User user, String subject, String nextChange) {}

    public Optional<Identity> identity(Connection connection, String email, boolean lock) throws SQLException {
        String sql = """
                SELECT *, CASE WHEN username_changed_at + INTERVAL '30 DAY' > NOW() THEN TO_CHAR(username_changed_at + INTERVAL '30 DAY', 'DD/MM/YYYY HH24:MI:SS') ELSE NULL END AS next_change
                FROM app_user WHERE lower(email) = lower(?)
                """ + (lock ? " FOR UPDATE" : "");
        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            try (var row = statement.executeQuery()) {
                return row.next() ? Optional.of(new Identity(mapUser(row), row.getString("google_sub"),
                        row.getString("next_change"))) : Optional.empty();
            }
        }
    }

    public void bindGoogle(Connection connection, Long id, String subject) throws SQLException {
        try (var statement = connection.prepareStatement("""
                UPDATE app_user SET google_sub=? WHERE user_id=? AND role='STUDENT'
                AND status='ACTIVE' AND google_sub IS NULL
                """)) {
            statement.setString(1, subject);
            statement.setLong(2, id);
            if (statement.executeUpdate() != 1) throw new SecurityException("Không thể liên kết tài khoản.");
        }
    }

    public void rename(Connection connection, Long id, String username) throws SQLException {
        try (var statement = connection.prepareStatement("""
                UPDATE app_user SET username=?, username_changed_at=NOW()
                WHERE user_id=? AND role='STUDENT' AND status='ACTIVE'
                AND (username_changed_at IS NULL OR username_changed_at + INTERVAL '30 DAY' <= NOW())
                """)) {
            statement.setString(1, username);
            statement.setLong(2, id);
            if (statement.executeUpdate() != 1) throw new IllegalStateException("Chưa thể đổi tên người dùng.");
        }
    }

    private User mapUser(ResultSet resultSet) throws SQLException {
        return new User(
                resultSet.getLong("user_id"),
                resultSet.getString("username"),
                resultSet.getString("email"),
                resultSet.getString("password_hash"),
                resultSet.getString("role"),
                resultSet.getString("status"),
                resultSet.getTimestamp("created_at").toLocalDateTime(),
                resultSet.getTimestamp("updated_at").toLocalDateTime(),
                resultSet.getLong("session_version")
        );
    }
}
