package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studentmarketplace.models.ProductImage;

public class ProductImageRepository {
    public List<ProductImage> all() throws SQLException {
        String sql = "SELECT * FROM product_image";
        List<ProductImage> productImages = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                productImages.add(mapProductImage(resultSet));
            }
        }
        return productImages;
    }

    public Optional<ProductImage> findById(Long id) throws SQLException {
        String sql = "SELECT * FROM product_image WHERE image_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapProductImage(resultSet));
                }
            }
        }
        return Optional.empty();
    }
    
    public List<ProductImage> findByProductId(Long productId) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return findByProductId(connection, productId);
        }
    }

    public List<ProductImage> findByProductId(Connection connection, Long productId) throws SQLException {
        String sql = "SELECT * FROM product_image WHERE product_id = ? ORDER BY sort_order ASC, image_id ASC";
        List<ProductImage> productImages = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, productId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    productImages.add(mapProductImage(resultSet));
                }
            }
            return productImages;
        }
    }

    public Long insert(ProductImage productImage) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return insert(connection, productImage);
        }
    }

    public Optional<ProductImage> findByStoragePath(String path) throws SQLException {
        String sql = "SELECT * FROM product_image WHERE storage_path = ? LIMIT 1";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, path);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(mapProductImage(result)) : Optional.empty();
            }
        }
    }

    public Long insert(Connection connection, ProductImage productImage) throws SQLException {
        String sql = "INSERT INTO product_image (product_id, storage_path, alt_text, sort_order) VALUES (?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, productImage.getProductId());
            statement.setString(2, productImage.getStoragePath());
            statement.setString(3, productImage.getAltText());
            statement.setInt(4, productImage.getSortOrder());
            int affectedRows = statement.executeUpdate();
            if (affectedRows == 0) {
                throw new SQLException("Tạo hình ảnh sản phẩm thất bại.");
            }
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                } else {
                    throw new SQLException("Tạo hình ảnh sản phẩm thất bại. Không nhận được ID.");
                }
            }
        }
    }

    public int update(ProductImage productImage) throws SQLException {
        String sql = "UPDATE product_image SET storage_path = ?, alt_text = ?, sort_order = ? WHERE image_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, productImage.getStoragePath());
            statement.setString(2, productImage.getAltText());
            statement.setInt(3, productImage.getSortOrder());
            statement.setLong(4, productImage.getImageId());
            return statement.executeUpdate();
        }
    }

    public int delete(Long imageId) throws SQLException {
        String sql = "DELETE FROM product_image WHERE image_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, imageId);
            return statement.executeUpdate();
        }
    }

    private ProductImage mapProductImage(ResultSet resultSet) throws SQLException {
        return new ProductImage(
                resultSet.getLong("image_id"),
                resultSet.getLong("product_id"),
                resultSet.getString("storage_path"),
                resultSet.getString("alt_text"),
                resultSet.getInt("sort_order"),
                resultSet.getTimestamp("created_at").toLocalDateTime()
        );
    }
}
