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
    private static final String LISTING_SELECT = """
            SELECT p.*, c.category_name, seller.username AS seller_name, cover.storage_path, cover.alt_text
            FROM product p
            JOIN category c ON c.category_id = p.category_id AND c.status = 'ACTIVE'
            JOIN user seller ON seller.user_id = p.seller_id AND seller.status = 'ACTIVE'
            LEFT JOIN product_image cover ON cover.image_id = (
                SELECT i.image_id FROM product_image i WHERE i.product_id = p.product_id
                ORDER BY i.sort_order, i.image_id LIMIT 1
            )
            """;
    private static final String AVAILABLE_LISTINGS = LISTING_SELECT
            + " WHERE p.status = 'ACTIVE' AND p.stock_quantity > 0";
    // Accepted orders reserve stock before a sale is complete.
    private static final String PUBLIC_LISTINGS = LISTING_SELECT + """
            WHERE (p.status = 'SOLD' OR (p.status = 'ACTIVE' AND (
                p.stock_quantity > 0 OR (
                    EXISTS (SELECT 1 FROM market_order o WHERE o.product_id = p.product_id AND o.status = 'COMPLETED')
                    AND NOT EXISTS (SELECT 1 FROM market_order o WHERE o.product_id = p.product_id
                        AND o.stock_reserved_on_accept = TRUE AND o.status IN
                        ('PENDING_PAYMENT','PAID_BANK_TRANSFER','PAID_COD','AWAITING_CONFIRMATION','DISPUTED'))
                )
            )))
            """;

    public record Listing(Product product, String categoryName, String sellerName, String imagePath, String imageAlt) {}

    public List<Listing> searchListings(String keyword, Long categoryId, BigDecimal minPrice, BigDecimal maxPrice,
                                        String condition, String sort, int limit, long offset) throws SQLException {
        List<Object> parameters = new ArrayList<>();
        StringBuilder sql = new StringBuilder();
        if (categoryId != null) {
            sql.append("""
                    WITH RECURSIVE selected_categories(category_id) AS (
                        SELECT category_id FROM category WHERE category_id = ? AND status = 'ACTIVE'
                        UNION DISTINCT
                        SELECT c.category_id FROM category c
                        JOIN selected_categories parent ON c.parent_id = parent.category_id
                        WHERE c.status = 'ACTIVE'
                    )
                    """);
            parameters.add(categoryId);
        }
        sql.append(AVAILABLE_LISTINGS);
        if (keyword != null) {
            String pattern = "%" + keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
            sql.append(" AND (p.title LIKE ? ESCAPE '!' OR p.description LIKE ? ESCAPE '!')");
            parameters.add(pattern);
            parameters.add(pattern);
        }
        if (categoryId != null) {
            sql.append(" AND p.category_id IN (SELECT category_id FROM selected_categories)");
        }
        if (minPrice != null) {
            sql.append(" AND p.price >= ?");
            parameters.add(minPrice);
        }
        if (maxPrice != null) {
            sql.append(" AND p.price <= ?");
            parameters.add(maxPrice);
        }
        if (condition != null) {
            sql.append(" AND p.item_condition = ?");
            parameters.add(condition);
        }
        String order = switch (sort) {
            case "newest" -> "p.created_at DESC, p.product_id DESC";
            case "oldest" -> "p.created_at ASC, p.product_id ASC";
            case "price_asc" -> "p.price ASC, p.product_id DESC";
            case "price_desc" -> "p.price DESC, p.product_id DESC";
            default -> throw new IllegalArgumentException("Kiểu sắp xếp không hợp lệ.");
        };
        sql.append(" ORDER BY ").append(order).append(" LIMIT ? OFFSET ?");
        parameters.add(limit);
        parameters.add(offset);

        List<Listing> listings = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            for (int i = 0; i < parameters.size(); i++) {
                statement.setObject(i + 1, parameters.get(i));
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    listings.add(mapListing(resultSet));
                }
            }
        }
        return listings;
    }

    public List<Listing> publicListingsBySeller(Long sellerId) throws SQLException {
        String sql = PUBLIC_LISTINGS + " AND p.seller_id = ? ORDER BY p.created_at DESC, p.product_id DESC";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, sellerId);
            try (ResultSet rows = statement.executeQuery()) {
                List<Listing> listings = new ArrayList<>();
                while (rows.next()) listings.add(mapListing(rows));
                return listings;
            }
        }
    }

    public Optional<Listing> findPublicListing(Long id) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return findListing(connection, PUBLIC_LISTINGS, id);
        }
    }

    public Optional<Listing> findAvailableListing(Long id) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return findAvailableListing(connection, id);
        }
    }

    public Optional<Listing> findAvailableListing(Connection connection, Long id) throws SQLException {
        return findListing(connection, AVAILABLE_LISTINGS, id);
    }

    private Optional<Listing> findListing(Connection connection, String query, Long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(query + " AND p.product_id = ?")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapListing(resultSet)) : Optional.empty();
            }
        }
    }

    public Optional<Product> lockOwned(Connection connection, Long id, Long sellerId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT * FROM product WHERE product_id = ? AND seller_id = ? FOR UPDATE")) {
            statement.setLong(1, id);
            statement.setLong(2, sellerId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(mapProduct(result)) : Optional.empty();
            }
        }
    }

    public int updateOwned(Product product) throws SQLException {
        String sql = """
                UPDATE product SET category_id = ?, title = ?, description = ?, price = ?,
                    stock_quantity = ?, item_condition = ?
                WHERE product_id = ? AND seller_id = ? AND moderation_hold=FALSE AND status IN ('DRAFT','ACTIVE','HIDDEN')
                  AND (stock_quantity = ? OR NOT EXISTS (
                      SELECT 1 FROM market_order o WHERE o.product_id = product.product_id
                      AND o.status IN ('PENDING_PAYMENT','PAID_BANK_TRANSFER','PAID_COD','AWAITING_CONFIRMATION','DISPUTED')
                  ))
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, product.getCategoryId());
            statement.setString(2, product.getTitle());
            statement.setString(3, product.getDescription());
            statement.setBigDecimal(4, product.getPrice());
            statement.setInt(5, product.getStockQuantity());
            statement.setString(6, product.getItemCondition());
            statement.setLong(7, product.getProductId());
            statement.setLong(8, product.getSellerId());
            statement.setInt(9, product.getStockQuantity());
            return statement.executeUpdate();
        }
    }

    public int updateOwnedStatus(Long id, Long sellerId, String status) throws SQLException {
        String sql = """
                UPDATE product SET status = ?
                WHERE product_id = ? AND seller_id = ? AND moderation_hold=FALSE AND status IN ('DRAFT','ACTIVE','HIDDEN')
                  AND (? <> 'ACTIVE' OR stock_quantity > 0)
                  AND (? <> 'SOLD' OR NOT EXISTS (
                      SELECT 1 FROM market_order o WHERE o.product_id = product.product_id
                      AND o.status IN ('PENDING_PAYMENT','PAID_BANK_TRANSFER','PAID_COD','AWAITING_CONFIRMATION','DISPUTED')
                  ))
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status);
            statement.setLong(2, id);
            statement.setLong(3, sellerId);
            statement.setString(4, status);
            statement.setString(5, status);
            return statement.executeUpdate();
        }
    }

    public int moderate(Connection connection, Long id, String status) throws SQLException {
        String sql = """
                UPDATE product p JOIN category c ON c.category_id = p.category_id
                JOIN user seller ON seller.user_id = p.seller_id
                SET p.status = ?, p.moderation_hold=FALSE
                WHERE p.product_id = ? AND (
                    (? = 'HIDDEN' AND p.status = 'ACTIVE')
                    OR (? = 'ACTIVE' AND p.status = 'HIDDEN' AND p.stock_quantity > 0
                        AND c.status = 'ACTIVE' AND seller.status = 'ACTIVE')
                    OR (? = 'REMOVED' AND p.status IN ('DRAFT','ACTIVE','HIDDEN','SOLD'))
                )
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status);
            statement.setLong(2, id);
            statement.setString(3, status);
            statement.setString(4, status);
            statement.setString(5, status);
            return statement.executeUpdate();
        }
    }

    private Listing mapListing(ResultSet resultSet) throws SQLException {
        return new Listing(mapProduct(resultSet), resultSet.getString("category_name"),
                resultSet.getString("seller_name"), resultSet.getString("storage_path"), resultSet.getString("alt_text"));
    }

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
        try (Connection connection = DatabaseConnection.getConnection()) {
            return insert(connection, product);
        }
    }

    public Long insert(Connection connection, Product product) throws SQLException {
        String sql = "INSERT INTO product (seller_id, category_id, title, description, price, stock_quantity, item_condition, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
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
