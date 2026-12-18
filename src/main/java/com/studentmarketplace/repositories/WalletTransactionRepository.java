package com.studentmarketplace.repositories;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studentmarketplace.models.WalletTransaction;
import com.studentmarketplace.utilities.JdbcUtil;

public class WalletTransactionRepository {
    public record Balance(BigDecimal available, BigDecimal held) {}

    public void lockSeller(Connection connection, Long seller) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT user_id FROM user WHERE user_id = ? FOR UPDATE")) {
            statement.setLong(1, seller);
            try (ResultSet row = statement.executeQuery()) {
                if (!row.next()) throw new SQLException("Không tìm thấy chủ ví.");
            }
        }
    }

    public Balance balance(Connection connection, Long seller) throws SQLException {
        String sql = """
                SELECT COALESCE(SUM(CASE
                         WHEN transaction_type IN ('SALE_CREDIT', 'WITHDRAWAL_RELEASE', 'ADJUSTMENT') THEN amount
                         WHEN transaction_type IN ('WITHDRAWAL_HOLD', 'REFUND_DEBIT') THEN -amount
                         ELSE 0 END), 0) AS available,
                       COALESCE(SUM(CASE
                         WHEN transaction_type = 'WITHDRAWAL_HOLD' THEN amount
                         WHEN transaction_type IN ('WITHDRAWAL_RELEASE', 'WITHDRAWAL_PAID') THEN -amount
                         ELSE 0 END), 0) AS held
                FROM wallet_transaction WHERE seller_id = ?
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, seller);
            try (ResultSet row = statement.executeQuery()) {
                row.next();
                return new Balance(row.getBigDecimal("available"), row.getBigDecimal("held"));
            }
        }
    }

    public boolean hasSaleCredit(Connection connection, Long orderId) throws SQLException {
        return hasEntry(connection, "SELECT 1 FROM wallet_transaction WHERE order_id = ? AND transaction_type = 'SALE_CREDIT'", orderId);
    }

    public boolean hasWithdrawalHold(Connection connection, Long withdrawalId) throws SQLException {
        return hasEntry(connection, "SELECT 1 FROM wallet_transaction WHERE withdrawal_id = ? AND transaction_type = 'WITHDRAWAL_HOLD'", withdrawalId);
    }

    private boolean hasEntry(Connection connection, String sql, Long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet row = statement.executeQuery()) {
                return row.next();
            }
        }
    }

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
        try (Connection connection = DatabaseConnection.getConnection()) {
            return findBySellerId(connection, sellerId);
        }
    }

    public List<WalletTransaction> findBySellerId(Connection connection, Long sellerId) throws SQLException {
        String sql = "SELECT * FROM wallet_transaction WHERE seller_id = ? ORDER BY wallet_transaction_id DESC";
        List<WalletTransaction> walletTransactions = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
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
        try (Connection connection = DatabaseConnection.getConnection()) {
            return insert(connection, walletTransaction);
        }
    }

    public Long insert(Connection connection, WalletTransaction walletTransaction) throws SQLException {
        String sql = "INSERT INTO wallet_transaction (seller_id, order_id, withdrawal_id, transaction_type, amount, note) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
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
                resultSet.getObject("created_at", LocalDateTime.class)
        );
    }
}
