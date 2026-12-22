package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

import com.studentmarketplace.models.ProductDetail;

public class ProductDetailRepository {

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