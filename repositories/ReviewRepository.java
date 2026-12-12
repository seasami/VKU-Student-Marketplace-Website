package repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import models.Review;
import utils.JdbcUtility;

public class ReviewRepository {
    public Optional<Review> findById(Long reviewId) throws SQLException {
        String sql = "SELECT * FROM review WHERE review_id = ?";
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
        String sql = "SELECT * FROM review WHERE order_id = ?";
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
        String sql = "SELECT * FROM review WHERE reviewer_id = ?";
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
        String sql = "SELECT * FROM review WHERE reviewee_id = ?";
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
        String sql = "SELECT * FROM review WHERE order_id = ? AND reviewer_id = ?";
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

    public Long insert(Review review) throws SQLException {
        String sql = "INSERT INTO review (order_id, buyer_id, seller_id, reviewer_id, reviewee_id, rating, comment) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, review.getOrderId());
            statement.setLong(2, review.getBuyerId());
            statement.setLong(3, review.getSellerId());
            statement.setLong(4, review.getReviewerId());
            statement.setLong(5, review.getRevieweeId());
            statement.setInt(6, review.getRating());
            JdbcUtility.setNullableString(statement, 7, review.getComment());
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
            JdbcUtility.setNullableString(statement, 2, review.getComment());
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