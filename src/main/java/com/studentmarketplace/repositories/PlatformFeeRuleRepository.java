package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studentmarketplace.models.PlatformFeeRule;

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

    public Optional<PlatformFeeRule> findActiveAt(Connection connection, LocalDateTime dateTime) throws SQLException {
        String sql = "SELECT * FROM platform_fee_rule "
                + "WHERE is_active = TRUE "
                + "AND effective_from <= ? "
                + "AND (effective_to IS NULL OR effective_to >= ?) "
                + "ORDER BY effective_from DESC, fee_rule_id DESC LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, dateTime);
            statement.setObject(2, dateTime);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapPlatformFeeRule(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public Long insert(Connection connection, PlatformFeeRule rule) throws SQLException {
        String sql = "INSERT INTO platform_fee_rule "
                + "(fee_rate, effective_from, effective_to, is_active) VALUES (?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(
                     sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setBigDecimal(1, rule.getFeeRate());
            statement.setObject(2, rule.getEffectiveFrom());
            statement.setObject(3, rule.getEffectiveTo());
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

    public int deactivate(Connection connection, Long feeRuleId) throws SQLException {
        String sql = "UPDATE platform_fee_rule SET is_active = FALSE "
                + "WHERE fee_rule_id = ? AND is_active = TRUE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, feeRuleId);
            return statement.executeUpdate();
        }
    }

    private PlatformFeeRule mapPlatformFeeRule(ResultSet resultSet) throws SQLException {
        return new PlatformFeeRule(
                resultSet.getLong("fee_rule_id"),
                resultSet.getBigDecimal("fee_rate"),
                resultSet.getObject("effective_from", LocalDateTime.class),
                resultSet.getObject("effective_to", LocalDateTime.class),
                resultSet.getBoolean("is_active"),
                resultSet.getObject("created_at", LocalDateTime.class)
        );
    }
}
