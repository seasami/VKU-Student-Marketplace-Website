package com.studentmarketplace.repositories;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studentmarketplace.models.Product;

public class ProductRepository {
    public List<Product> all() throws SQLException {
        String sql = "SELECT * FROM product";
        List<Product> products = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                products.add(mapProduct(resultSet));
            }
        }
        return products;
    }

    public Optional<Product> findById(Long id) throws SQLException {
        String sql = "SELECT * FROM product WHERE product_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapProduct(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<Product> findByTitle(String title) throws SQLException {
        String sql = "SELECT * FROM product WHERE title = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, title);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapProduct(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<Product> findBySellerId(Long sellerId) throws SQLException {
        String sql = "SELECT * FROM product WHERE seller_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, sellerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapProduct(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public List<Product> search(String title, Long categoryId, Long sellerId, String description, BigDecimal price, Integer stockQuantity, String itemCondition, String status) throws SQLException {
        String sql = "SELECT * FROM product WHERE 1=1";
        List<Object> parameters = new ArrayList<>();

        if (title != null && !title.isBlank()) {
            sql += " AND title LIKE ?";
            parameters.add("%" + title + "%");
        }
        if (categoryId != null) {
            sql += " AND category_id = ?";
            parameters.add(categoryId);
        }
        if (sellerId != null) {
            sql += " AND seller_id = ?";
            parameters.add(sellerId);
        }
        if (description != null && !description.isBlank()) {
            sql += " AND description LIKE ?";
            parameters.add("%" + description + "%");
        }
        if (price != null) {
            sql += " AND price = ?";
            parameters.add(price);
        }
        if (stockQuantity != null) {
            sql += " AND stock_quantity = ?";
            parameters.add(stockQuantity);
        }
        if (itemCondition != null && !itemCondition.isBlank()) {
            sql += " AND item_condition = ?";
            parameters.add(itemCondition);
        }
        if (status != null && !status.isBlank()) {
            sql += " AND status = ?";
            parameters.add(status);
        }

        List<Product> products = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < parameters.size(); i++) {
                statement.setObject(i + 1, parameters.get(i));
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    products.add(mapProduct(resultSet));
                }
            }
        }
        return products;
    }

    public Long insert(Product product) throws SQLException {
        String sql = "INSERT INTO product (seller_id, category_id, title, description, price, stock_quantity, item_condition, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, product.getSellerId());
            statement.setLong(2, product.getCategoryId());
            statement.setString(3, product.getTitle());
            statement.setString(4, product.getDescription());
            statement.setBigDecimal(5, product.getPrice());
            statement.setInt(6, product.getStockQuantity());
            statement.setString(7, product.getItemCondition());
            statement.setString(8, product.getStatus());
            int affectedRows = statement.executeUpdate();
            if (affectedRows == 0) {
                throw new SQLException("Tạo sản phẩm thất bại.");
            }
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                } else {
                    throw new SQLException("Tạo sản phẩm thất bại. Không nhận được ID.");
                }
            }
        }
    }

    public int update(Product product) throws SQLException {
        String sql = "UPDATE product SET seller_id = ?, category_id = ?, title = ?, description = ?, price = ?, stock_quantity = ?, item_condition = ?, status = ? WHERE product_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, product.getSellerId());
            statement.setLong(2, product.getCategoryId());
            statement.setString(3, product.getTitle());
            statement.setString(4, product.getDescription());
            statement.setBigDecimal(5, product.getPrice());
            statement.setInt(6, product.getStockQuantity());
            statement.setString(7, product.getItemCondition());
            statement.setString(8, product.getStatus());
            statement.setLong(9, product.getProductId());
            return statement.executeUpdate();
        }
    }

    public int delete(Long productId) throws SQLException {
        String sql = "DELETE FROM product WHERE product_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, productId);
            return statement.executeUpdate();
        }
    }

    private Product mapProduct(ResultSet resultSet) throws SQLException {
        return new Product(
                resultSet.getLong("product_id"),
                resultSet.getLong("seller_id"),
                resultSet.getLong("category_id"),
                resultSet.getString("title"),
                resultSet.getString("description"),
                resultSet.getBigDecimal("price"),
                resultSet.getInt("stock_quantity"),
                resultSet.getString("item_condition"),
                resultSet.getString("status"),
                resultSet.getTimestamp("created_at").toLocalDateTime(),
                resultSet.getTimestamp("updated_at").toLocalDateTime()
        );
    }
}