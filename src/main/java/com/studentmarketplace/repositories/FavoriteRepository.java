package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.studentmarketplace.models.Favorite;

public class FavoriteRepository {
    public record SavedListing(String id, String title, java.math.BigDecimal price, boolean available, String imagePath) {}

    public List<SavedListing> listSaved(Long userId) throws SQLException {
        String sql = """
                SELECT p.product_id, p.title, p.price, cover.storage_path,
                       (p.status = 'ACTIVE' AND p.stock_quantity > 0 AND seller.status = 'ACTIVE'
                        AND c.status = 'ACTIVE') AS available
                FROM favorite f
                JOIN product p ON p.product_id = f.product_id
                JOIN category c ON c.category_id = p.category_id
                JOIN user seller ON seller.user_id = p.seller_id
                LEFT JOIN product_image cover ON cover.image_id = (
                    SELECT i.image_id FROM product_image i WHERE i.product_id = p.product_id
                    ORDER BY i.sort_order, i.image_id LIMIT 1
                )
                WHERE f.user_id = ? ORDER BY f.created_at DESC, f.product_id DESC
                """;
        List<SavedListing> saved = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    boolean available = result.getBoolean("available");
                    saved.add(new SavedListing(result.getString("product_id"), result.getString("title"),
                            result.getBigDecimal("price"), available, available ? result.getString("storage_path") : null));
                }
            }
        }
        return saved;
    }

    public boolean contains(Long userId, Long productId) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT 1 FROM favorite WHERE user_id = ? AND product_id = ?")) {
            statement.setLong(1, userId);
            statement.setLong(2, productId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    public void saveAvailable(Long userId, Long productId) throws SQLException {
        String sql = """
                INSERT INTO favorite(user_id, product_id)
                SELECT ?, p.product_id FROM product p
                JOIN category c ON c.category_id = p.category_id AND c.status = 'ACTIVE'
                JOIN user seller ON seller.user_id = p.seller_id AND seller.status = 'ACTIVE'
                WHERE p.product_id = ? AND p.status = 'ACTIVE' AND p.stock_quantity > 0
                ON DUPLICATE KEY UPDATE created_at = favorite.created_at
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, productId);
            statement.executeUpdate();
        }
    }
    public List<Favorite> all() throws SQLException {
        String sql = "SELECT * FROM favorite";
        List<Favorite> favorites = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                favorites.add(mapFavorite(resultSet));
            }
        }
        return favorites;
    }

    public List<Favorite> findByUserId(Long userId) throws SQLException {
        String sql = "SELECT * FROM favorite WHERE user_id = ?";
        List<Favorite> favorites = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    favorites.add(mapFavorite(resultSet));
                }
            }
            return favorites;
        }
    }

    public List<Favorite> findByProductId(Long productId) throws SQLException {
        String sql = "SELECT * FROM favorite WHERE product_id = ?";
        List<Favorite> favorites = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, productId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    favorites.add(mapFavorite(resultSet));
                }
            }
            return favorites;
        }
    }

    public boolean insert(Favorite favorite) throws SQLException {
        String sql = "INSERT INTO favorite (user_id, product_id) VALUES (?, ?)";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, favorite.getUserId());
            statement.setLong(2, favorite.getProductId());
            int affectedRows = statement.executeUpdate();
            return affectedRows > 0;
        }
    }

    public int delete(Long userId, Long productId) throws SQLException {
        String sql = "DELETE FROM favorite WHERE user_id = ? AND product_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, productId);
            return statement.executeUpdate();
        }
    }

    private Favorite mapFavorite(ResultSet resultSet) throws SQLException {
        return new Favorite(
                resultSet.getLong("user_id"),
                resultSet.getLong("product_id"),
                resultSet.getTimestamp("created_at").toLocalDateTime()
        );
    }
}
