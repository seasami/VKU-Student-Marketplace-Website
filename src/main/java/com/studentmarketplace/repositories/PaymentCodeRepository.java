package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studentmarketplace.models.PaymentCode;

public class PaymentCodeRepository {
    public Optional<PaymentCode> findById(Long codeId) throws SQLException {
        String sql = "SELECT * FROM payment_code WHERE payment_code_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, codeId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapPaymentCode(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<PaymentCode> findByCodeHash(String codeHash) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return findByCodeHash(connection, codeHash);
        }
    }

    public Optional<PaymentCode> findByCodeHash(Connection connection, String codeHash) throws SQLException {
        String sql = "SELECT * FROM payment_code WHERE code_hash = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, codeHash);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapPaymentCode(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public List<PaymentCode> findByOrderId(Long orderId) throws SQLException {
        String sql = "SELECT * FROM payment_code WHERE order_id = ?";
        List<PaymentCode> paymentCodes = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    paymentCodes.add(mapPaymentCode(resultSet));
                }
            }
        }
        return paymentCodes;
    }

    public Long insert(PaymentCode paymentCode) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return insert(connection, paymentCode);
        }
    }

    public Long insert(Connection connection, PaymentCode paymentCode) throws SQLException {
        String sql = "INSERT INTO payment_code (order_id, code_hash, amount, expires_at) SELECT order_id, ?, ?, ? FROM market_order WHERE order_id = ? AND payment_method = 'BANK_TRANSFER'";
        try (PreparedStatement statement = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, paymentCode.getCodeHash());
            statement.setBigDecimal(2, paymentCode.getAmount());
            statement.setObject(3, paymentCode.getExpiresAt());
            statement.setLong(4, paymentCode.getOrderId());
            int affectedRows = statement.executeUpdate();
            if (affectedRows == 0) {
                throw new SQLException("Chỉ có thể tạo mã thanh toán cho đơn chuyển khoản hợp lệ.");
            }
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                } else {
                    throw new SQLException("Tạo mã thanh toán thất bại. Không nhận được ID.");
                }
            }
        }
    }

    public int markAsUsed(Long codeId) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return markAsUsed(connection, codeId);
        }
    }

    public int markAsUsed(Connection connection, Long codeId) throws SQLException {
        String sql = "UPDATE payment_code SET status = 'USED', used_at = CURRENT_TIMESTAMP WHERE payment_code_id = ? AND status = 'PENDING' AND expires_at > CURRENT_TIMESTAMP";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, codeId);
            return statement.executeUpdate();
        }
    }

    public int markAsExpired(Long codeId) throws SQLException {
        String sql = "UPDATE payment_code SET status = 'EXPIRED' WHERE payment_code_id = ? AND status = 'PENDING' AND expires_at <= CURRENT_TIMESTAMP";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, codeId);
            return statement.executeUpdate();
        }
    }

    public int cancel(Long codeId) throws SQLException {
        String sql = "UPDATE payment_code SET status = 'CANCELLED' WHERE payment_code_id = ? AND status = 'PENDING'";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, codeId);
            return statement.executeUpdate();
        }
    }

    public void invalidatePending(Connection connection, Long orderId) throws SQLException {
        String sql = """
                UPDATE payment_code
                SET status = IF(expires_at <= CURRENT_TIMESTAMP, 'EXPIRED', 'CANCELLED')
                WHERE order_id = ? AND status = 'PENDING'
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            statement.executeUpdate();
        }
    }

    private PaymentCode mapPaymentCode(ResultSet resultSet) throws SQLException {
        LocalDateTime usedAt = resultSet.getObject("used_at", LocalDateTime.class);
        return new PaymentCode(
                resultSet.getLong("payment_code_id"),
                resultSet.getLong("order_id"),
                resultSet.getString("code_hash"),
                resultSet.getBigDecimal("amount"),
                resultSet.getString("status"),
                resultSet.getObject("expires_at", LocalDateTime.class),
                usedAt,
                resultSet.getObject("created_at", LocalDateTime.class)
        );
    }
}
