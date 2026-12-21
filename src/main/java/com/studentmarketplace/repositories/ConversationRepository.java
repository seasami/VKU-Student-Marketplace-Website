package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studentmarketplace.models.Conversation;
import com.studentmarketplace.models.MarketOrder;
import com.studentmarketplace.utilities.JdbcUtil;

public class ConversationRepository {
    public record ConversationSummary(Conversation conversation, String title, String counterparty, boolean avatar, String preview,
                                      java.time.LocalDateTime latest, long unreadCount) {}

    private static final String CONVERSATION_SUMMARIES = """
            SELECT c.*, p.title, other.username AS counterparty,
                   EXISTS(SELECT 1 FROM user_avatar a WHERE a.user_id=other.user_id) AS avatar,
                   CASE WHEN last_msg.image_data IS NOT NULL THEN 'Ảnh' ELSE LEFT(last_msg.body,100) END AS preview,
                   last_msg.sent_at AS latest,
                   (SELECT COUNT(*) FROM message m WHERE m.conversation_id = c.conversation_id
                         AND m.sender_id <> ? AND m.read_at IS NULL) AS unread_count
            FROM conversation c
            JOIN product p ON p.product_id = c.product_id
            JOIN user other ON other.user_id = CASE WHEN c.buyer_id = ? THEN c.seller_id ELSE c.buyer_id END
            LEFT JOIN message last_msg ON last_msg.message_id=(
                SELECT m.message_id FROM message m WHERE m.conversation_id=c.conversation_id
                ORDER BY m.sent_at DESC,m.message_id DESC LIMIT 1)
            WHERE (c.buyer_id = ? OR c.seller_id = ?)
            """;

    public Optional<Conversation> findForOrder(MarketOrder order) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return findForOrder(connection, order);
        }
    }

    public Optional<Conversation> findForOrder(Connection connection, MarketOrder order) throws SQLException {
        return findByParties(connection, order.getProductId(), order.getBuyerId(), order.getSellerId());
    }

    private Optional<Conversation> findByParties(Connection connection, Long productId, Long buyerId, Long sellerId)
            throws SQLException {
        String sql = "SELECT * FROM conversation WHERE product_id = ? AND buyer_id = ? AND seller_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, productId);
            statement.setLong(2, buyerId);
            statement.setLong(3, sellerId);
            try (ResultSet row = statement.executeQuery()) {
                return row.next() ? Optional.of(mapConversation(row)) : Optional.empty();
            }
        }
    }

    public void ensureForOrder(Connection connection, MarketOrder order) throws SQLException {
        ensure(connection, order.getProductId(), order.getBuyerId(), order.getSellerId(), order.getOrderId());
    }

    public Long start(Long productId, Long buyerId, Long sellerId) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            ensure(connection, productId, buyerId, sellerId, null);
            return findByParties(connection, productId, buyerId, sellerId)
                    .orElseThrow(() -> new SQLException("Không tìm thấy cuộc trò chuyện vừa tạo.")).getConversationId();
        }
    }

    private void ensure(Connection connection, Long productId, Long buyerId, Long sellerId, Long orderId)
            throws SQLException {
        String sql = """
                INSERT INTO conversation (product_id, buyer_id, seller_id, order_id) VALUES (?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE order_id = COALESCE(conversation.order_id, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, productId);
            statement.setLong(2, buyerId);
            statement.setLong(3, sellerId);
            JdbcUtil.setNullableLong(statement, 4, orderId);
            JdbcUtil.setNullableLong(statement, 5, orderId);
            statement.executeUpdate();
        }
    }

    public List<ConversationSummary> listForParticipant(Long actor) throws SQLException {
        String sql = CONVERSATION_SUMMARIES + """
                ORDER BY COALESCE(last_msg.sent_at,c.updated_at) DESC, c.conversation_id DESC
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bindParticipant(statement, actor);
            try (ResultSet rows = statement.executeQuery()) {
                List<ConversationSummary> summaries = new ArrayList<>();
                while (rows.next()) summaries.add(mapSummary(rows));
                return summaries;
            }
        }
    }

    public Optional<ConversationSummary> findForParticipant(Long id, Long actor) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(CONVERSATION_SUMMARIES + " AND c.conversation_id = ?")) {
            bindParticipant(statement, actor);
            statement.setLong(5, id);
            try (ResultSet row = statement.executeQuery()) {
                return row.next() ? Optional.of(mapSummary(row)) : Optional.empty();
            }
        }
    }

    private static void bindParticipant(PreparedStatement statement, Long actor) throws SQLException {
        statement.setLong(1, actor);
        statement.setLong(2, actor);
        statement.setLong(3, actor);
        statement.setLong(4, actor);
    }

    private ConversationSummary mapSummary(ResultSet row) throws SQLException {
        return new ConversationSummary(mapConversation(row), row.getString("title"), row.getString("counterparty"),
                row.getBoolean("avatar"),row.getString("preview"),row.getObject("latest",java.time.LocalDateTime.class),
                row.getLong("unread_count"));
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
