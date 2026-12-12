package repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import models.Favorite;

public class FavoriteRepository {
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

    public Optional<Favorite> findById(Long id) throws SQLException {
        String sql = "SELECT * FROM favorite WHERE favorite_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapFavorite(resultSet));
                }
            }
        }
        return Optional.empty();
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

    public int delete(Long favoriteId) throws SQLException {
        String sql = "DELETE FROM favorite WHERE favorite_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, favoriteId);
            return statement.executeUpdate();
        }
    }

    private Favorite mapFavorite(ResultSet resultSet) throws SQLException {
        return new Favorite(
                resultSet.getLong("user_id"),
                resultSet.getLong("product_id"),
                resultSet.getTimestamp("create_at").toLocalDateTime()
        );
    }
}