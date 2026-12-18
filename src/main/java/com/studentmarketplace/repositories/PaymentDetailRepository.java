package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Optional;

import com.studentmarketplace.models.PaymentDetail;
import com.studentmarketplace.utilities.JdbcUtil;

public class PaymentDetailRepository {
    public Optional<PaymentDetail> findById(Long id) throws SQLException {
        String sql = "SELECT * FROM payment_detail WHERE payment_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapPaymentDetail(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<PaymentDetail> findByOrderId(Long orderId) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return findByOrderId(connection, orderId);
        }
    }

    public Optional<PaymentDetail> findByOrderId(Connection connection, Long orderId) throws SQLException {
        String sql = "SELECT * FROM payment_detail WHERE order_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapPaymentDetail(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<PaymentDetail> findByPaymentCodeId(Long paymentCodeId) throws SQLException {
        String sql = "SELECT * FROM payment_detail WHERE payment_code_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, paymentCodeId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapPaymentDetail(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public Long insert(PaymentDetail paymentDetail) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return insert(connection, paymentDetail);
        }
    }

    public Long insert(Connection connection, PaymentDetail paymentDetail) throws SQLException {
        String sql = "INSERT INTO payment_detail (order_id, payment_code_id, amount, fee_rule_id, fee_rate_snapshot, fee_amount, seller_net_amount) SELECT ?, pc.payment_code_id, ?, ?, ?, ?, ? FROM payment_code pc JOIN market_order mo ON mo.order_id = pc.order_id WHERE pc.payment_code_id = ? AND pc.order_id = ? AND mo.payment_method = 'BANK_TRANSFER'";
        try (PreparedStatement statement = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, paymentDetail.getOrderId());
            statement.setBigDecimal(2, paymentDetail.getAmount());
            JdbcUtil.setNullableLong(statement, 3, paymentDetail.getFeeRuleId());
            statement.setBigDecimal(4, paymentDetail.getFeeRateSnapshot());
            statement.setBigDecimal(5, paymentDetail.getFeeAmount());
            statement.setBigDecimal(6, paymentDetail.getSellerNetAmount());
            statement.setLong(7, paymentDetail.getPaymentCodeId());
            statement.setLong(8, paymentDetail.getOrderId());
            int affectedRows = statement.executeUpdate();
            if (affectedRows == 0) {
                throw new SQLException("Chỉ có thể tạo chi tiết thanh toán cho đơn chuyển khoản hợp lệ.");
            }
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                } else {
                    throw new SQLException("Tạo chi tiết thanh toán thất bại. Không nhận được ID.");
                }
            }
        }
    }

    public int updateStatus(Long paymentDetailId, String newStatus) throws SQLException {
        String sql = "UPDATE payment_detail SET status = ? WHERE payment_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, newStatus);
            statement.setLong(2, paymentDetailId);
            return statement.executeUpdate();
        }
    }

    private PaymentDetail mapPaymentDetail(ResultSet resultSet) throws SQLException {
        Long feeRuleId = resultSet.getObject("fee_rule_id", Long.class);
        return new PaymentDetail(
                resultSet.getLong("payment_id"),
                resultSet.getLong("order_id"),
                resultSet.getLong("payment_code_id"),
                resultSet.getBigDecimal("amount"),
                feeRuleId,
                resultSet.getBigDecimal("fee_rate_snapshot"),
                resultSet.getBigDecimal("fee_amount"),
                resultSet.getBigDecimal("seller_net_amount"),
                resultSet.getString("status"),
                resultSet.getObject("confirmed_at", LocalDateTime.class)
        );
    }
}
