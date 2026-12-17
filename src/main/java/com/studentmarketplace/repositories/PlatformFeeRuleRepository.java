package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studentmarketplace.models.PlatformFeeRule;
import com.studentmarketplace.utilities.JdbcUtil;

public class PlatformFeeRuleRepository {
    public List<PlatformFeeRule> all() throws SQLException {
        String sql = "SELECT * FROM platform_fee_rule ORDER BY effective_from DESC";
        List<PlatformFeeRule> rules = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                rules.add(mapPlatformFeeRule(resultSet));
            }
        }
        return rules;
    }

    public Optional<PlatformFeeRule> findById(Long feeRuleId) throws SQLException {
        String sql = "SELECT * FROM platform_fee_rule WHERE fee_rule_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, feeRuleId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapPlatformFeeRule(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public List<PlatformFeeRule> findActiveRules() throws SQLException {
        String sql = "SELECT * FROM platform_fee_rule WHERE is_active = TRUE "
                + "ORDER BY effective_from DESC";
        List<PlatformFeeRule> rules = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                rules.add(mapPlatformFeeRule(resultSet));
            }
        }
        return rules;
    }

    public Optional<PlatformFeeRule> findActiveAt(LocalDateTime dateTime) throws SQLException {
        String sql = "SELECT * FROM platform_fee_rule "
                + "WHERE is_active = TRUE "
                + "AND effective_from <= ? "
                + "AND (effective_to IS NULL OR effective_to >= ?) "
                + "ORDER BY effective_from DESC LIMIT 1";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            Timestamp timestamp = Timestamp.valueOf(dateTime);
            statement.setTimestamp(1, timestamp);
            statement.setTimestamp(2, timestamp);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapPlatformFeeRule(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<PlatformFeeRule> findActiveRule(LocalDateTime dateTime) throws SQLException {
        return findActiveAt(dateTime);
    }

    public Optional<PlatformFeeRule> findCurrent() throws SQLException {
        return findActiveAt(LocalDateTime.now());
    }

    public Long insert(PlatformFeeRule rule) throws SQLException {
        String sql = "INSERT INTO platform_fee_rule "
                + "(fee_rate, effective_from, effective_to, is_active) VALUES (?, ?, ?, ?)";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setBigDecimal(1, rule.getFeeRate());
            statement.setTimestamp(2, Timestamp.valueOf(rule.getEffectiveFrom()));
            JdbcUtil.setNullableTimestamp(statement, 3, rule.getEffectiveTo());
            statement.setBoolean(4, rule.getActive() != null ? rule.getActive() : true);
            int affectedRows = statement.executeUpdate();
            if (affectedRows == 0) {
                throw new SQLException("Tạo quy tắc phí nền tảng thất bại.");
            }
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                }
                throw new SQLException("Tạo quy tắc phí nền tảng thất bại. Không nhận được ID.");
            }
        }
    }

    public int update(PlatformFeeRule rule) throws SQLException {
        String sql = "UPDATE platform_fee_rule "
                + "SET fee_rate = ?, effective_from = ?, effective_to = ?, is_active = ? "
                + "WHERE fee_rule_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBigDecimal(1, rule.getFeeRate());
            statement.setTimestamp(2, Timestamp.valueOf(rule.getEffectiveFrom()));
            JdbcUtil.setNullableTimestamp(statement, 3, rule.getEffectiveTo());
            statement.setBoolean(4, rule.getActive() != null ? rule.getActive() : true);
            statement.setLong(5, rule.getFeeRuleId());
            return statement.executeUpdate();
        }
    }

    public int deactivate(Long feeRuleId) throws SQLException {
        String sql = "UPDATE platform_fee_rule SET is_active = FALSE, effective_to = CURRENT_TIMESTAMP "
                + "WHERE fee_rule_id = ? AND is_active = TRUE";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, feeRuleId);
            return statement.executeUpdate();
        }
    }

    public int delete(Long feeRuleId) throws SQLException {
        String sql = "DELETE FROM platform_fee_rule WHERE fee_rule_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, feeRuleId);
            return statement.executeUpdate();
        }
    }

    private PlatformFeeRule mapPlatformFeeRule(ResultSet resultSet) throws SQLException {
        Timestamp effectiveTo = resultSet.getTimestamp("effective_to");
        Timestamp createdAt = resultSet.getTimestamp("created_at");
        return new PlatformFeeRule(
                resultSet.getLong("fee_rule_id"),
                resultSet.getBigDecimal("fee_rate"),
                resultSet.getTimestamp("effective_from").toLocalDateTime(),
                effectiveTo == null ? null : effectiveTo.toLocalDateTime(),
                resultSet.getBoolean("is_active"),
                createdAt == null ? null : createdAt.toLocalDateTime()
        );
    }
}