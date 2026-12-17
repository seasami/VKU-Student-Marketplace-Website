package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studentmarketplace.models.WalletTransaction;
import com.studentmarketplace.utilities.JdbcUtil;

public class WalletTransactionRepository {
    public Optional<WalletTransaction> findById(Long walletTransactionId) throws SQLException {
        String sql = "SELECT * FROM wallet_transaction WHERE wallet_transaction_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, walletTransactionId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapWalletTransaction(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public List<WalletTransaction> findBySellerId(Long sellerId) throws SQLException {
        String sql = "SELECT * FROM wallet_transaction WHERE seller_id = ?";
        List<WalletTransaction> walletTransactions = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, sellerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    walletTransactions.add(mapWalletTransaction(resultSet));
                }
            }
        }
        return walletTransactions;
    }

    public List<WalletTransaction> findByOrderId(Long orderId) throws SQLException {
        String sql = "SELECT * FROM wallet_transaction WHERE order_id = ?";
        List<WalletTransaction> walletTransactions = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    walletTransactions.add(mapWalletTransaction(resultSet));
                }
            }
        }
        return walletTransactions;
    }

    public List<WalletTransaction> findByWithdrawalId(Long withdrawalId) throws SQLException {
        String sql = "SELECT * FROM wallet_transaction WHERE withdrawal_id = ?";
        List<WalletTransaction> walletTransactions = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, withdrawalId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    walletTransactions.add(mapWalletTransaction(resultSet));
                }
            }
        }
        return walletTransactions;
    }

    public Long insert(WalletTransaction walletTransaction) throws SQLException {
        String sql = "INSERT INTO wallet_transaction (seller_id, order_id, withdrawal_id, transaction_type, amount, note) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, walletTransaction.getSellerId());
            JdbcUtil.setNullableLong(statement, 2, walletTransaction.getOrderId());
            JdbcUtil.setNullableLong(statement, 3, walletTransaction.getWithdrawalId());
            statement.setString(4, walletTransaction.getTransactionType());
            statement.setBigDecimal(5, walletTransaction.getAmount());
            JdbcUtil.setNullableString(statement, 6, walletTransaction.getNote());
            int affectedRows = statement.executeUpdate();
            if (affectedRows == 0) {
                throw new SQLException("Tạo giao dịch ví thất bại.");
            }
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                } else {
                    throw new SQLException("Tạo giao dịch ví thất bại. Không nhận được ID.");
                }
            }
        }
    }

    private WalletTransaction mapWalletTransaction(ResultSet resultSet) throws SQLException {
        Long orderId = resultSet.getObject("order_id", Long.class);
        Long withdrawalId = resultSet.getObject("withdrawal_id", Long.class);
        String note = resultSet.getString("note");
        return new WalletTransaction(
                resultSet.getLong("wallet_transaction_id"),
                resultSet.getLong("seller_id"),
                orderId,
                withdrawalId,
                resultSet.getString("transaction_type"),
                resultSet.getBigDecimal("amount"),
                note,
                resultSet.getTimestamp("created_at").toLocalDateTime()
        );
    }
}