package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studentmarketplace.models.Report;
import com.studentmarketplace.utilities.JdbcUtil;

public class ReportRepository {
    public Optional<Report> findById(Long reportId) throws SQLException {
        String sql = "SELECT * FROM report WHERE report_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, reportId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapReport(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public List<Report> findByReporterId(Long reporterId) throws SQLException {
        String sql = "SELECT * FROM report WHERE reporter_id = ?";
        List<Report> reports = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, reporterId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    reports.add(mapReport(resultSet));
                }
            }
        }
        return reports;
    }

    public List<Report> findByStatus(String status) throws SQLException {
        String sql = "SELECT * FROM report WHERE status = ?";
        List<Report> reports = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    reports.add(mapReport(resultSet));
                }
            }
        }
        return reports;
    }

    public List<Report> findByTargetProduct(Long targetProductId) throws SQLException {
        String sql = "SELECT * FROM report WHERE target_type = 'PRODUCT' AND target_product_id = ?";
        List<Report> reports = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, targetProductId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    reports.add(mapReport(resultSet));
                }
            }
        }
        return reports;
    }

    public List<Report> findByTargetUser(Long targetUserId) throws SQLException {
        String sql = "SELECT * FROM report WHERE target_type = 'USER' AND target_user_id = ?";
        List<Report> reports = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, targetUserId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    reports.add(mapReport(resultSet));
                }
            }
        }
        return reports;
    }

    public List<Report> findByTargetMessage(Long targetMessageId) throws SQLException {
        String sql = "SELECT * FROM report WHERE target_type = 'MESSAGE' AND target_message_id = ?";
        List<Report> reports = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, targetMessageId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    reports.add(mapReport(resultSet));
                }
            }
        }
        return reports;
    }

    public List<Report> findByTargetReview(Long targetReviewId) throws SQLException {
        String sql = "SELECT * FROM report WHERE target_type = 'REVIEW' AND target_review_id = ?";
        List<Report> reports = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, targetReviewId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    reports.add(mapReport(resultSet));
                }
            }
        }
        return reports;
    }

    public Long insert(Report report) throws SQLException {
        String sql = "INSERT INTO report (reporter_id, target_type, target_product_id, target_user_id, target_message_id, target_review_id, reason, details) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, report.getReporterId());
            statement.setString(2, report.getTargetType());
            JdbcUtil.setNullableLong(statement, 3, report.getTargetProductId());
            JdbcUtil.setNullableLong(statement, 4, report.getTargetUserId());
            JdbcUtil.setNullableLong(statement, 5, report.getTargetMessageId());
            JdbcUtil.setNullableLong(statement, 6, report.getTargetReviewId());
            statement.setString(7, report.getReason());
            JdbcUtil.setNullableString(statement, 8, report.getDetails());
            int affectedRows = statement.executeUpdate();
            if (affectedRows == 0) {
                throw new SQLException("Tạo báo cáo thất bại.");
            }
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                } else {
                    throw new SQLException("Tạo báo cáo thất bại. Không nhận được ID.");
                }
            }
        }
    }

    public int updateStatus(Long reportId) throws SQLException {
        String sql = "UPDATE report SET status = 'IN_PROGRESS' WHERE report_id = ? AND status = 'PENDING'";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, reportId);
            return statement.executeUpdate();
        }
    }

    public int handle(Long reportId, Long adminId, String newStatus, String adminNote) throws SQLException {
        String sql = "UPDATE report SET status = ?, handled_by = ?, handled_at = CURRENT_TIMESTAMP, resolution_note = ? WHERE report_id = ? AND status IN('PENDING', 'IN_PROGRESS')";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, newStatus);
            statement.setLong(2, adminId);
            JdbcUtil.setNullableString(statement, 3, adminNote);
            statement.setLong(4, reportId);
            return statement.executeUpdate();
        }
    }

    private Report mapReport(ResultSet resultSet) throws SQLException {
        Long targetProductId = resultSet.getObject("target_product_id", Long.class);
        Long targetUserId = resultSet.getObject("target_user_id", Long.class);
        Long targetMessageId = resultSet.getObject("target_message_id", Long.class);
        Long targetReviewId = resultSet.getObject("target_review_id", Long.class);
        String details = resultSet.getObject("details", String.class);
        Long handledBy = resultSet.getObject("handled_by", Long.class);
        LocalDateTime handledAt = resultSet.getObject("handled_at", LocalDateTime.class);
        String resolutionNote = resultSet.getObject("resolution_note", String.class);
        return new Report(
                resultSet.getLong("report_id"),
                resultSet.getLong("reporter_id"),
                resultSet.getString("target_type"),
                targetProductId,
                targetUserId,
                targetMessageId,
                targetReviewId,   
                resultSet.getString("reason"),
                details,
                resultSet.getString("status"),
                handledBy,
                handledAt,
                resolutionNote,
                resultSet.getTimestamp("created_at").toLocalDateTime()
        );
    }   
}