package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studentmarketplace.models.ProductDetail;
import com.studentmarketplace.utilities.JdbcUtil;

public class ProductDetailRepository {
    public List<ProductDetail> all() throws SQLException {
        String sql = "SELECT * FROM product_detail";
        List<ProductDetail> productDetails = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                productDetails.add(mapProductDetail(resultSet));
            }
        }
        return productDetails;
    }

    public Optional<ProductDetail> findById(Long id) throws SQLException {
        String sql = "SELECT * FROM product_detail WHERE product_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapProductDetail(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public List<ProductDetail> search(String brand, String model, String specifications, String conditionNotes, Integer purchaseYear, String meetUpArea) throws SQLException {
        String sql = "SELECT * FROM product_detail WHERE 1=1";
        List<Object> parameters = new ArrayList<>();

        if (brand != null && !brand.isBlank()) {
            sql += " AND brand LIKE ?";
            parameters.add("%" + brand + "%");
        }
        if (model != null && !model.isBlank()) {
            sql += " AND model LIKE ?";
            parameters.add("%" + model + "%");
        }
        if (specifications != null && !specifications.isBlank()) {
            sql += " AND CAST(specifications AS CHAR) LIKE ?";
            parameters.add("%" + specifications + "%");
        }
        if (conditionNotes != null && !conditionNotes.isBlank()) {
            sql += " AND condition_notes LIKE ?";
            parameters.add("%" + conditionNotes + "%");
        }
        if (purchaseYear != null) {
            sql += " AND purchase_year = ?";
            parameters.add(purchaseYear);
        }
        if (meetUpArea != null && !meetUpArea.isBlank()) {
            sql += " AND meetup_area LIKE ?";
            parameters.add("%" + meetUpArea + "%");
        }

        List<ProductDetail> productDetails = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            for (int i = 0; i < parameters.size(); i++) {
                statement.setObject(i + 1, parameters.get(i));
            }

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    productDetails.add(mapProductDetail(resultSet));
                }
            }
        }
        return productDetails;
    }

    public boolean insert(ProductDetail productDetail) throws SQLException {
        String sql = "INSERT INTO product_detail (product_id, brand, model, specifications, condition_notes, purchase_year, meetup_area) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, productDetail.getProductId());
            statement.setString(2, productDetail.getBrand());
            statement.setString(3, productDetail.getModel());
            statement.setString(4, productDetail.getSpecifications());
            statement.setString(5, productDetail.getConditionNotes());
            JdbcUtil.setNullableInt(statement, 6, productDetail.getPurchaseYear());  
            statement.setString(7, productDetail.getMeetUpArea());

            int affectedRows = statement.executeUpdate();
            return affectedRows > 0;
        }
    }

    public int update(ProductDetail productDetail) throws SQLException {
        String sql = "UPDATE product_detail SET brand = ?, model = ?, specifications = ?, condition_notes = ?, purchase_year = ?, meetup_area = ? WHERE product_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, productDetail.getBrand());
            statement.setString(2, productDetail.getModel());
            statement.setString(3, productDetail.getSpecifications());
            statement.setString(4, productDetail.getConditionNotes());
            JdbcUtil.setNullableInt(statement, 5, productDetail.getPurchaseYear());
            statement.setString(6, productDetail.getMeetUpArea());
            statement.setLong(7, productDetail.getProductId());
            return statement.executeUpdate();
        }
    }

    public int delete(Long productId) throws SQLException {
        String sql = "DELETE FROM product_detail WHERE product_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, productId);
            return statement.executeUpdate();
        }
    }

    private ProductDetail mapProductDetail(ResultSet resultSet) throws SQLException {
        Integer purchaseYear = resultSet.getObject("purchase_year", Integer.class);
        return new ProductDetail(
                resultSet.getLong("product_id"),
                resultSet.getString("brand"),
                resultSet.getString("model"),
                resultSet.getString("specifications"),
                resultSet.getString("condition_notes"),
                purchaseYear,
                resultSet.getString("meetup_area")
        );
    }
}