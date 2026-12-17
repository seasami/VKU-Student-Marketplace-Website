package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studentmarketplace.models.Category;
import com.studentmarketplace.utilities.JdbcUtil;

public class CategoryRepository {
    public List<Category> all() throws SQLException {
        String sql = "SELECT * FROM category";
        List<Category> categories = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                categories.add(mapCategory(resultSet));
            }
        }
        return categories;
    }

    public Optional<Category> findById(Long id) throws SQLException {
        String sql = "SELECT * FROM category WHERE category_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapCategory(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<Category> findByName(String categoryName) throws SQLException {
        String sql = "SELECT * FROM category WHERE category_name = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, categoryName);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapCategory(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public List<Category> findByParentId(Long parentCategoryId) throws SQLException {
        String sql = parentCategoryId == null
                ? "SELECT * FROM category WHERE parent_id IS NULL"
                : "SELECT * FROM category WHERE parent_id = ?";
        List<Category> categories = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (parentCategoryId != null) {
                statement.setLong(1, parentCategoryId);
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    categories.add(mapCategory(resultSet));
                }
            }
        }
        return categories;
    }

    public List<Category> search(String categoryName, Long parentCategoryId, String status, String description) throws SQLException {
        String sql = "SELECT * FROM category WHERE 1=1";
        List<Object> parameters = new ArrayList<>();

        if (categoryName != null && !categoryName.isBlank()) {
            sql += " AND category_name LIKE ?";
            parameters.add("%" + categoryName + "%");
        }
        if (parentCategoryId != null) {
            sql += " AND parent_id = ?";
            parameters.add(parentCategoryId);
        }
        if (status != null && !status.isBlank()) {
            sql += " AND status = ?";
            parameters.add(status);
        }
        if (description != null && !description.isBlank()) {
            sql += " AND description LIKE ?";
            parameters.add("%" + description + "%");
        }

        List<Category> categories = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < parameters.size(); i++) {
                statement.setObject(i + 1, parameters.get(i));
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    categories.add(mapCategory(resultSet));
                }
            }
        }
        return categories;
    }

    public Long insert(Category category) throws SQLException {
        String sql = "INSERT INTO category (parent_id, category_name, description, status) VALUES (?, ?, ?, ?)";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            JdbcUtil.setNullableLong(statement, 1, category.getParentCategoryId());
            statement.setString(2, category.getCategoryName());
            statement.setString(3, category.getDescription());
            statement.setString(4, category.getStatus());
            int affectedRows = statement.executeUpdate();
            if (affectedRows == 0) {
                throw new SQLException("Tạo danh mục thất bại.");
            }
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                }
                throw new SQLException("Tạo danh mục thất bại. Không nhận được ID.");
            }
        }
    }

    public int update(Category category) throws SQLException {
        String sql = "UPDATE category SET parent_id = ?, category_name = ?, description = ?, status = ? WHERE category_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            JdbcUtil.setNullableLong(statement, 1, category.getParentCategoryId());
            statement.setString(2, category.getCategoryName());
            statement.setString(3, category.getDescription());
            statement.setString(4, category.getStatus());
            statement.setLong(5, category.getCategoryId());
            return statement.executeUpdate();
        }
    }

    public int delete(Long categoryId) throws SQLException {
        String sql = "DELETE FROM category WHERE category_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, categoryId);
            return statement.executeUpdate();
        }
    }

    private Category mapCategory(ResultSet resultSet) throws SQLException {
        Long parentCategoryId = resultSet.getObject("parent_id", Long.class);
        return new Category(
                resultSet.getLong("category_id"),
                parentCategoryId,
                resultSet.getString("category_name"),
                resultSet.getString("description"),
                resultSet.getString("status"),
                resultSet.getTimestamp("created_at").toLocalDateTime()
        );
    }
}