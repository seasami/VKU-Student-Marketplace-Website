package com.studentmarketplace.repositories;

import java.sql.SQLException;
import java.util.Optional;

public class AvatarRepository {
    public boolean exists(Long userId) throws SQLException {
        try (var connection = DatabaseConnection.getConnection();
             var statement = connection.prepareStatement("SELECT 1 FROM user_avatar WHERE user_id = ?")) {
            statement.setLong(1, userId);
            try (var result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    public Optional<byte[]> find(Long userId) throws SQLException {
        try (var connection = DatabaseConnection.getConnection();
             var statement = connection.prepareStatement("SELECT image_data FROM user_avatar WHERE user_id = ?")) {
            statement.setLong(1, userId);
            try (var result = statement.executeQuery()) {
                return result.next() ? Optional.of(result.getBytes("image_data")) : Optional.empty();
            }
        }
    }

    public void save(Long userId, byte[] image) throws SQLException {
        String sql = """
                INSERT INTO user_avatar (user_id, image_data) VALUES (?, ?)
                ON CONFLICT (user_id) DO UPDATE SET image_data = EXCLUDED.image_data
                """;
        try (var connection = DatabaseConnection.getConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setBytes(2, image);
            statement.executeUpdate();
        }
    }

    public void delete(Long userId) throws SQLException {
        try (var connection = DatabaseConnection.getConnection();
             var statement = connection.prepareStatement("DELETE FROM user_avatar WHERE user_id = ?")) {
            statement.setLong(1, userId);
            statement.executeUpdate();
        }
    }
}
