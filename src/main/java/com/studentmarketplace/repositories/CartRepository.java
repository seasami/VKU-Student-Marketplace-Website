package com.studentmarketplace.repositories;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CartRepository {
    public record Item(String productId, String title, String seller, int quantity, BigDecimal price,
                       int stock, boolean available) {}

    public List<Item> list(Long buyer) throws SQLException {
        String sql = """
                SELECT p.product_id, p.title, s.username, i.quantity, p.price, p.stock_quantity,
                       (p.status = 'ACTIVE' AND p.stock_quantity > 0 AND s.status = 'ACTIVE'
                        AND c.status = 'ACTIVE') AS available
                FROM cart_item i
                JOIN product p ON p.product_id = i.product_id
                JOIN app_user s ON s.user_id = p.seller_id
                JOIN category c ON c.category_id = p.category_id
                WHERE i.buyer_id = ?
                ORDER BY i.updated_at DESC, p.product_id DESC
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, buyer);
            try (ResultSet rows = statement.executeQuery()) {
                List<Item> items = new ArrayList<>();
                while (rows.next()) {
                    items.add(new Item(rows.getString("product_id"), rows.getString("title"), rows.getString("username"),
                            rows.getInt("quantity"), rows.getBigDecimal("price"), rows.getInt("stock_quantity"),
                            rows.getBoolean("available")));
                }
                return items;
            }
        }
    }

    public void save(Long buyer, Long product, int quantity) throws SQLException {
        String sql = """
                INSERT INTO cart_item (buyer_id, product_id, quantity) VALUES (?, ?, ?)
                ON CONFLICT (buyer_id,product_id) DO UPDATE SET quantity = ?, updated_at = CURRENT_TIMESTAMP
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, buyer);
            statement.setLong(2, product);
            statement.setInt(3, quantity);
            statement.setInt(4, quantity);
            statement.executeUpdate();
        }
    }

    public Optional<Integer> lockQuantity(Connection connection, Long buyer, Long product) throws SQLException {
        String sql = "SELECT quantity FROM cart_item WHERE buyer_id = ? AND product_id = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, buyer);
            statement.setLong(2, product);
            try (ResultSet row = statement.executeQuery()) {
                return row.next() ? Optional.of(row.getInt("quantity")) : Optional.empty();
            }
        }
    }

    public void delete(Long buyer, Long product) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            delete(connection, buyer, product);
        }
    }

    public void delete(Connection connection, Long buyer, Long product) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM cart_item WHERE buyer_id = ? AND product_id = ?")) {
            statement.setLong(1, buyer);
            statement.setLong(2, product);
            statement.executeUpdate();
        }
    }
}
