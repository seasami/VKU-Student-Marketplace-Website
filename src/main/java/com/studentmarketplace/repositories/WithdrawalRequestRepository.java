package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studentmarketplace.models.WithdrawalRequest;

public class WithdrawalRequestRepository {
    public Optional<WithdrawalRequest> findById(Long withdrawalId) throws SQLException {
        String sql = "SELECT * FROM withdrawal_request WHERE withdrawal_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, withdrawalId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapWithdrawalRequest(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public List<WithdrawalRequest> findBySellerId(Long sellerId) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return findBySellerId(connection, sellerId);
        }
    }

    public List<WithdrawalRequest> findBySellerId(Connection connection, Long sellerId) throws SQLException {
        String sql = "SELECT * FROM withdrawal_request WHERE seller_id = ? ORDER BY withdrawal_id DESC";
        List<WithdrawalRequest> withdrawalRequests = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, sellerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    withdrawalRequests.add(mapWithdrawalRequest(resultSet));
                }
            }
        }
        return withdrawalRequests;
    }

    public List<WithdrawalRequest> findByStatus(String status) throws SQLException {
        String sql = "SELECT * FROM withdrawal_request WHERE (? IS NULL OR status = ?) ORDER BY requested_at DESC, withdrawal_id DESC";
        List<WithdrawalRequest> withdrawalRequests = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status);
            statement.setString(2, status);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    withdrawalRequests.add(mapWithdrawalRequest(resultSet));
                }
            }
        }
        return withdrawalRequests;
    }

    public Long insert(WithdrawalRequest withdrawalRequest) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return insert(connection, withdrawalRequest);
        }
    }

    public Long insert(Connection connection, WithdrawalRequest withdrawalRequest) throws SQLException {
        String sql = "INSERT INTO withdrawal_request (seller_id, amount, seller_note) VALUES (?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, withdrawalRequest.getSellerId());
            statement.setBigDecimal(2, withdrawalRequest.getAmount());
            statement.setString(3, withdrawalRequest.getSellerNote());
            int affectedRows = statement.executeUpdate();
            if (affectedRows == 0) {
                throw new SQLException("Tạo yêu cầu rút tiền thất bại.");
            }
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                } else {
                    throw new SQLException("Tạo yêu cầu rút tiền thất bại. Không nhận được ID.");
                }
            }
        }
    }

    public int approve(Long adminId, String adminNote, Long withdrawalRequestId) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return approve(connection, adminId, adminNote, withdrawalRequestId);
        }
    }

    public int approve(Connection connection, Long adminId, String adminNote, Long withdrawalRequestId) throws SQLException {
        String sql = "UPDATE withdrawal_request SET status = 'APPROVED', processed_at = CURRENT_TIMESTAMP, processed_by = ?, admin_note = ? WHERE withdrawal_id = ? AND status = 'PENDING'";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, adminId);
            statement.setString(2, adminNote);
            statement.setLong(3, withdrawalRequestId);
            return statement.executeUpdate();
        }
    }

    public int reject(Long adminId, String adminNote, Long withdrawalRequestId) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return reject(connection, adminId, adminNote, withdrawalRequestId);
        }
    }

    public int reject(Connection connection, Long adminId, String adminNote, Long withdrawalRequestId) throws SQLException {
        String sql = "UPDATE withdrawal_request SET status = 'REJECTED', processed_at = CURRENT_TIMESTAMP, processed_by = ?, admin_note = ? WHERE withdrawal_id = ? AND status = 'PENDING'";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, adminId);
            statement.setString(2, adminNote);
            statement.setLong(3, withdrawalRequestId);
            return statement.executeUpdate();
        }
    }

    public int cancel(Long withdrawalRequestId, Long sellerId) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return cancel(connection, withdrawalRequestId, sellerId);
        }
    }

    public int cancel(Connection connection, Long withdrawalRequestId, Long sellerId) throws SQLException {
        String sql = "UPDATE withdrawal_request SET status = 'CANCELLED' WHERE withdrawal_id = ? AND seller_id = ? AND status = 'PENDING'";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, withdrawalRequestId);
            statement.setLong(2, sellerId);
            return statement.executeUpdate();
        }
    }

    private WithdrawalRequest mapWithdrawalRequest(ResultSet resultSet) throws SQLException {
        LocalDateTime processedAt = resultSet.getObject("processed_at", LocalDateTime.class);
        Long processedBy = resultSet.getObject("processed_by", Long.class);
        return new WithdrawalRequest(
                resultSet.getLong("withdrawal_id"),
                resultSet.getLong("seller_id"),
                resultSet.getBigDecimal("amount"),
                resultSet.getString("status"),
                resultSet.getObject("requested_at", LocalDateTime.class),
                processedAt,
                processedBy,
                resultSet.getString("seller_note"),
                resultSet.getString("admin_note")
        );
    }
}
