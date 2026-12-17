package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studentmarketplace.models.Conversation;

public class ConversationRepository {
    public Optional<Conversation> findForOrder(com.studentmarketplace.models.MarketOrder order) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return findForOrder(connection, order);
        }
    }

    public Optional<Conversation> findForOrder(Connection connection, com.studentmarketplace.models.MarketOrder order) throws SQLException {
        String sql = "SELECT * FROM conversation WHERE product_id = ? AND buyer_id = ? AND seller_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, order.getProductId());
            statement.setLong(2, order.getBuyerId());
            statement.setLong(3, order.getSellerId());
            try (ResultSet row = statement.executeQuery()) {
                return row.next() ? Optional.of(mapConversation(row)) : Optional.empty();
            }
        }
    }

    public void ensureForOrder(Connection connection, com.studentmarketplace.models.MarketOrder order) throws SQLException {
        String sql = """
                INSERT INTO conversation (product_id, buyer_id, seller_id, order_id) VALUES (?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE order_id = COALESCE(conversation.order_id, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, order.getProductId());
            statement.setLong(2, order.getBuyerId());
            statement.setLong(3, order.getSellerId());
            statement.setLong(4, order.getOrderId());
            statement.setLong(5, order.getOrderId());
            statement.executeUpdate();
        }
    }
    public Optional<Conversation> findById(Long id) throws SQLException {
        String sql = "SELECT * FROM conversation WHERE conversation_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapConversation(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public List<Conversation> findByBuyerId(Long buyerId) throws SQLException {
        String sql = "SELECT * FROM conversation WHERE buyer_id = ? ORDER BY created_at DESC";
        List<Conversation> conversations = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, buyerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    conversations.add(mapConversation(resultSet));
                }
            }
        }
        return conversations;
    }

    public List<Conversation> findBySellerId(Long sellerId) throws SQLException {
        String sql = "SELECT * FROM conversation WHERE seller_id = ? ORDER BY created_at DESC";
        List<Conversation> conversations = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, sellerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    conversations.add(mapConversation(resultSet));
                }
            }
        }
        return conversations;
    }

    public List<Conversation> search(Long productId, Long buyerId, Long sellerId) throws SQLException {
        String sql = "SELECT * FROM conversation WHERE 1=1";
        List<Object> parameters = new ArrayList<>();

        if (productId != null) {
            sql += " AND product_id = ?";
            parameters.add(productId);
        }
        if (buyerId != null) {
            sql += " AND buyer_id = ?";
            parameters.add(buyerId);
        }
        if (sellerId != null) {
            sql += " AND seller_id = ?";
            parameters.add(sellerId);
        }

        List<Conversation> conversations = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < parameters.size(); i++) {
                statement.setObject(i + 1, parameters.get(i));
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    conversations.add(mapConversation(resultSet));
                }
            }
        }
        return conversations;
    }

    public Long insert(Conversation conversation) throws SQLException {
        String sql = "INSERT INTO conversation (product_id, buyer_id, seller_id) VALUES (?, ?, ?)";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, conversation.getProductId());
            statement.setLong(2, conversation.getBuyerId());
            statement.setLong(3, conversation.getSellerId());
            int affectedRows = statement.executeUpdate();
            if (affectedRows == 0) {
                throw new SQLException("Tạo cuộc trò chuyện thất bại.");
            }
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                } else {
                    throw new SQLException("Tạo cuộc trò chuyện thất bại. Không nhận được ID.");
                }
            }
        }
    }

    public int updateStatus(Long conversationId, String status) throws SQLException {
        String sql = "UPDATE conversation SET status = ? WHERE conversation_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status);
            statement.setLong(2, conversationId);
            return statement.executeUpdate();
        }
    }

    public int linkOrder(Long conversationId, Long orderId) throws SQLException {
        String sql = "UPDATE conversation SET order_id = ? WHERE conversation_id = ? AND order_id IS NULL";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            statement.setLong(2, conversationId);
            return statement.executeUpdate();
        }
    }

    private Conversation mapConversation(ResultSet resultSet) throws SQLException {
        Long orderId = resultSet.getObject("order_id", Long.class);
        return new Conversation(
                resultSet.getLong("conversation_id"),
                resultSet.getLong("product_id"),
                resultSet.getLong("buyer_id"),
                resultSet.getLong("seller_id"),
                orderId,
                resultSet.getString("status"),
                resultSet.getTimestamp("created_at").toLocalDateTime(),
                resultSet.getTimestamp("updated_at").toLocalDateTime()
        );
    }
}
