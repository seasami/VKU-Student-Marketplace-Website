package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studentmarketplace.models.Review;
import com.studentmarketplace.utilities.JdbcUtil;

public class ReviewRepository {
    public record BuyerReview(String buyer, int rating, String comment, java.time.LocalDate date) {}
    public record SellerReviews(double average, int total, List<BuyerReview> items) {}

    public SellerReviews sellerReviews(Long sellerId, boolean all) throws SQLException {
        String sql = """
                SELECT buyer.username, r.rating, r.comment, r.created_at,
                       ROUND(AVG(r.rating) OVER (), 1) AS average_rating, COUNT(*) OVER () AS total
                FROM review r
                JOIN market_order o ON o.order_id = r.order_id AND o.status = 'COMPLETED'
                JOIN user buyer ON buyer.user_id = o.buyer_id
                JOIN user seller ON seller.user_id = o.seller_id AND seller.status = 'ACTIVE'
                WHERE o.seller_id = ? AND r.reviewer_id = o.buyer_id
                  AND r.reviewee_id = o.seller_id AND r.hidden = FALSE
                ORDER BY r.created_at DESC, r.review_id DESC
                """ + (all ? "" : " LIMIT 3");
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, sellerId);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) return new SellerReviews(0, 0, List.of());
                double average = rows.getDouble("average_rating");
                int total = rows.getInt("total");
                List<BuyerReview> items = new ArrayList<>();
                do {
                    items.add(new BuyerReview(rows.getString("username"), rows.getInt("rating"),
                            rows.getString("comment"), rows.getDate("created_at").toLocalDate()));
                } while (rows.next());
                return new SellerReviews(average, total, items);
            }
        }
    }

    public Optional<Review> findById(Long reviewId) throws SQLException {
        String sql = "SELECT * FROM review WHERE hidden=FALSE AND review_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, reviewId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapReview(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public List<Review> findByOrderId(Long orderId) throws SQLException {
        String sql = "SELECT * FROM review WHERE hidden=FALSE AND order_id = ?";
        List<Review> reviews = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    reviews.add(mapReview(resultSet));
                }
            }
        }
        return reviews;
    }

    public List<Review> findByReviewerId(Long reviewerId) throws SQLException {
        String sql = "SELECT * FROM review WHERE hidden=FALSE AND reviewer_id = ?";
        List<Review> reviews = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, reviewerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    reviews.add(mapReview(resultSet));
                }
            }
        }
        return reviews;
    }

    public List<Review> findByRevieweeId(Long revieweeId) throws SQLException {
        String sql = "SELECT * FROM review WHERE hidden=FALSE AND reviewee_id = ?";
        List<Review> reviews = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, revieweeId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    reviews.add(mapReview(resultSet));
                }
            }
        }
        return reviews;
    }

    public Optional<Review> findByOrderIdAndReviewerId(Long orderId, Long reviewerId) throws SQLException {
        String sql = "SELECT * FROM review WHERE hidden=FALSE AND order_id = ? AND reviewer_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            statement.setLong(2, reviewerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapReview(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public boolean hasReviewed(Long orderId, Long reviewerId) throws SQLException {
        try (var c = DatabaseConnection.getConnection();
             var query = c.prepareStatement("SELECT 1 FROM review WHERE order_id=? AND reviewer_id=?")) {
            query.setLong(1, orderId);
            query.setLong(2, reviewerId);
            try (var result = query.executeQuery()) {
                return result.next();
            }
        }
    }

    public Long insert(Review review) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return insert(connection, review);
        }
    }

    public Long insert(Connection connection, Review review) throws SQLException {
        String sql = """
                INSERT INTO review (order_id, buyer_id, seller_id, reviewer_id, reviewee_id, rating, comment)
                SELECT mo.order_id, mo.buyer_id, mo.seller_id, ?, CASE WHEN mo.buyer_id = ? THEN mo.seller_id ELSE mo.buyer_id END, ?, ?
                FROM market_order AS mo WHERE mo.order_id = ? AND mo.status = 'COMPLETED' AND ? IN (mo.buyer_id, mo.seller_id)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, review.getReviewerId());
            statement.setLong(2, review.getReviewerId());
            statement.setInt(3, review.getRating());
            JdbcUtil.setNullableString(statement, 4, review.getComment());
            statement.setLong(5, review.getOrderId());
            statement.setLong(6, review.getReviewerId());
            int affectedRows = statement.executeUpdate();
            if (affectedRows == 0) {
                throw new SQLException("Thêm đánh giá thất bại.");
            }
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                } else {
                    throw new SQLException("Thêm đánh giá thất bại. Không nhận được ID.");
                }
            }
        }
    }

    public int update(Review review) throws SQLException {
        String sql = "UPDATE review SET rating = ?, comment = ? WHERE review_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, review.getRating());
            JdbcUtil.setNullableString(statement, 2, review.getComment());
            statement.setLong(3, review.getReviewId());
            return statement.executeUpdate();
        }
    }

    public int delete(Long reviewId) throws SQLException {
        String sql = "DELETE FROM review WHERE review_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, reviewId);
            return statement.executeUpdate();
        }
    }

    private Review mapReview(ResultSet resultSet) throws SQLException {
        String comment = resultSet.getObject("comment", String.class);
        return new Review(
                resultSet.getLong("review_id"),
                resultSet.getLong("order_id"),
                resultSet.getLong("buyer_id"),
                resultSet.getLong("seller_id"),
                resultSet.getLong("reviewer_id"),
                resultSet.getLong("reviewee_id"),
                resultSet.getInt("rating"),
                comment,
                resultSet.getTimestamp("created_at").toLocalDateTime()
        );
    }
}