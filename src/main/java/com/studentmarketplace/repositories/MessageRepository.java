package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studentmarketplace.models.Message;

public class MessageRepository {
    public List<Message> findByConversationId(Long conversationId) throws SQLException {
        String sql = "SELECT * FROM message WHERE conversation_id = ? ORDER BY sent_at ASC, message_id ASC";
        List<Message> messages = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, conversationId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    messages.add(mapMessage(resultSet));
                }
            }
        }
        return messages;
    }

    public Optional<Message> findById(Long id) throws SQLException {
        String sql = "SELECT * FROM message WHERE message_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapMessage(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public Long insert(Message message) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return insert(connection, message);
        }
    }

    public int insertForParticipant(Long conversationId, Long sender, String body) throws SQLException {
        String sql = """
                INSERT INTO message (conversation_id, buyer_id, seller_id, sender_id, body)
                SELECT conversation_id, buyer_id, seller_id, ?, ?
                FROM conversation
                WHERE conversation_id = ? AND status = 'OPEN' AND ? IN (buyer_id, seller_id)
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, sender);
            statement.setString(2, body);
            statement.setLong(3, conversationId);
            statement.setLong(4, sender);
            return statement.executeUpdate();
        }
    }

    public Long insert(Connection connection, Message message) throws SQLException {
        String sql = "INSERT INTO message (conversation_id, buyer_id, seller_id, sender_id, body) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, message.getConversationId());
            statement.setLong(2, message.getBuyerId());
            statement.setLong(3, message.getSellerId());
            statement.setLong(4, message.getSenderId());
            statement.setString(5, message.getBody());
            int affectedRows = statement.executeUpdate();
            if (affectedRows == 0) {
                throw new SQLException("Thêm tin nhắn thất bại.");
            }
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                } else {
                    throw new SQLException("Thêm tin nhắn thất bại. Không nhận được ID.");
                }
            }
        }
    }

    public int markAsRead(Long messageId, Long userId) throws SQLException {
        String sql = "UPDATE message SET read_at = CURRENT_TIMESTAMP WHERE message_id = ? AND sender_id <> ? AND read_at IS NULL";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, messageId);
            statement.setLong(2, userId);
            return statement.executeUpdate();
        }
    }

    public int markConversationAsRead(Long conversationId, Long userId) throws SQLException {
        String sql = "UPDATE message SET read_at = CURRENT_TIMESTAMP WHERE conversation_id = ? AND sender_id <> ? AND read_at IS NULL";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, conversationId);
            statement.setLong(2, userId);
            return statement.executeUpdate();
        }
    }

    public void markReadThrough(Long conversationId, Long userId, Long messageId) throws SQLException {
        String sql = """
                UPDATE message m JOIN message seen
                  ON seen.message_id = ? AND seen.conversation_id = m.conversation_id
                SET m.read_at = CURRENT_TIMESTAMP
                WHERE m.conversation_id = ? AND ? IN (m.buyer_id, m.seller_id)
                  AND m.sender_id <> ? AND m.read_at IS NULL AND m.message_id <= seen.message_id
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, messageId);
            statement.setLong(2, conversationId);
            statement.setLong(3, userId);
            statement.setLong(4, userId);
            statement.executeUpdate();
        }
    }

    private Message mapMessage(ResultSet resultSet) throws SQLException {
        LocalDateTime readAt = resultSet.getObject("read_at", LocalDateTime.class);
        return new Message(
                resultSet.getLong("message_id"),
                resultSet.getLong("conversation_id"),
                resultSet.getLong("buyer_id"),
                resultSet.getLong("seller_id"),
                resultSet.getLong("sender_id"),
                resultSet.getString("body"),
                resultSet.getObject("sent_at", LocalDateTime.class),
                readAt
        );
    }
}
