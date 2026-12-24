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
            JOIN app_user other ON other.user_id = CASE WHEN c.buyer_id = ? THEN c.seller_id ELSE c.buyer_id END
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
                ON CONFLICT (product_id,buyer_id,seller_id) DO UPDATE SET order_id = COALESCE(conversation.order_id, ?)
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
