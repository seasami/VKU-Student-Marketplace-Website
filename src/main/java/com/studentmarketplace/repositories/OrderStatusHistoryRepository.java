package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import com.studentmarketplace.models.OrderStatusHistory;
import com.studentmarketplace.utilities.JdbcUtil;

public class OrderStatusHistoryRepository {
    public List<OrderStatusHistory> findByOrderId(Long orderId) throws SQLException {
        String sql = "SELECT * FROM order_status_history WHERE order_id = ? ORDER BY created_at ASC, history_id ASC";
        List<OrderStatusHistory> historyList = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    historyList.add(mapOrderStatusHistory(resultSet));
                }
            }
        }
        return historyList;
    }

    public Long insert(OrderStatusHistory orderStatusHistory) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return insert(connection, orderStatusHistory);
        }
    }

    public Long insert(Connection connection, OrderStatusHistory orderStatusHistory) throws SQLException {
        String sql = "INSERT INTO order_status_history (order_id, changed_by, old_status, new_status, note) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, orderStatusHistory.getOrderId());
            JdbcUtil.setNullableLong(statement, 2, orderStatusHistory.getChangedBy());
            JdbcUtil.setNullableString(statement, 3, orderStatusHistory.getOldStatus());
            statement.setString(4, orderStatusHistory.getNewStatus());
            statement.setString(5, orderStatusHistory.getNote());
            int affectedRows = statement.executeUpdate();
            if (affectedRows == 0) {
                throw new SQLException("Tạo lịch sử trạng thái đơn hàng thất bại.");
            }
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                } else {
                    throw new SQLException("Tạo lịch sử trạng thái đơn hàng thất bại. Không nhận được ID.");
                }
            }
        }
    }

    private OrderStatusHistory mapOrderStatusHistory(ResultSet resultSet) throws SQLException {
        Long changedBy = resultSet.getObject("changed_by", Long.class);
        String oldStatus = resultSet.getObject("old_status", String.class);
        return new OrderStatusHistory(
                resultSet.getLong("history_id"),
                resultSet.getLong("order_id"),
                changedBy,
                oldStatus,
                resultSet.getString("new_status"),
                resultSet.getString("note"),
                resultSet.getTimestamp("created_at").toLocalDateTime()
        );
    }
}