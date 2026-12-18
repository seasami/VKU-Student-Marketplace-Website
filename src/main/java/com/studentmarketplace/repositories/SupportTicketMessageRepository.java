package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studentmarketplace.models.SupportTicketMessage;

public class SupportTicketMessageRepository {
    public Optional<SupportTicketMessage> findById(Long messageId) throws SQLException {
        String sql = "SELECT * FROM support_ticket_message WHERE message_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, messageId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapSupportTicketMessage(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public List<SupportTicketMessage> findByTicketId(Long ticketId) throws SQLException {
        String sql = "SELECT * FROM support_ticket_message WHERE ticket_id = ? ORDER BY sent_at ASC, message_id ASC";
        List<SupportTicketMessage> messages = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ticketId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    messages.add(mapSupportTicketMessage(resultSet));
                }
            }
        }
        return messages;
    }

    public List<SupportTicketMessage> findBySenderId(Long senderId) throws SQLException {
        String sql = "SELECT * FROM support_ticket_message WHERE sender_id = ?";
        List<SupportTicketMessage> messages = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, senderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    messages.add(mapSupportTicketMessage(resultSet));
                }
            }
        }
        return messages;
    }

    public Long insert(SupportTicketMessage message) throws SQLException {
        String sql = "INSERT INTO support_ticket_message (ticket_id, sender_id, body) VALUES (?, ?, ?)";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, message.getTicketId());
            statement.setLong(2, message.getSenderId());
            statement.setString(3, message.getBody());
            int affectedRows = statement.executeUpdate();
            if (affectedRows == 0) {
                throw new SQLException("Tạo tin nhắn ssupport ticket  thất bại.");
            }
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                } else {
                    throw new SQLException("Tạo tin nhắn support ticket  thất bại. Không nhận được ID.");
                }
            }
        }
    }

    public int markAsRead(Long messageId, Long readerId) throws SQLException {
        String sql = "UPDATE support_ticket_message SET read_at = CURRENT_TIMESTAMP WHERE message_id = ? AND sender_id <> ? AND read_at IS NULL";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, messageId);
            statement.setLong(2, readerId);
            return statement.executeUpdate();
        }
    }

    private SupportTicketMessage mapSupportTicketMessage(ResultSet resultSet) throws SQLException {
        LocalDateTime readAt = resultSet.getObject("read_at", LocalDateTime.class);
        return new SupportTicketMessage(
                resultSet.getLong("message_id"),
                resultSet.getLong("ticket_id"),
                resultSet.getLong("sender_id"),
                resultSet.getString("body"),
                resultSet.getObject("sent_at", LocalDateTime.class),
                readAt
        );
    }
}
