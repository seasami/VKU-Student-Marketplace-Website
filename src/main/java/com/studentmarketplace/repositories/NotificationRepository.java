package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.studentmarketplace.utilities.JdbcUtil;

public class NotificationRepository {
    public record Event(String kind, long id, long targetId, String product, String detail,
                        LocalDateTime createdAt, boolean unread) {}
    public record Feed(List<Event> events, long unreadCount) {}

    private static final String ORDER_EVENTS = """
            FROM market_order o
            JOIN order_status_history h ON h.order_id = o.order_id
            JOIN product p ON p.product_id = o.product_id
            CROSS JOIN viewer v
            LEFT JOIN order_notification_read r ON r.history_id = h.history_id AND r.user_id = v.user_id
            WHERE v.user_id IN (o.buyer_id, o.seller_id)
              AND NOT (h.changed_by IS NOT DISTINCT FROM v.user_id)
              AND NOT (h.old_status IS NOT DISTINCT FROM h.new_status)
              AND h.new_status IN ('PENDING_SELLER', 'PENDING_PAYMENT', 'REJECTED', 'CANCELLED',
                                   'AWAITING_CONFIRMATION', 'COMPLETED', 'DISPUTED', 'EXPIRED')
            """;

    private static final String FEED = """
            WITH viewer AS (SELECT CAST(? AS BIGINT) AS user_id),
            events AS (
                SELECT 'MESSAGE' AS kind, m.message_id AS event_id, m.conversation_id AS target_id,
                       p.title AS product, sender.username AS detail, m.sent_at AS created_at,
                       m.read_at IS NULL AS unread
                FROM conversation c
                JOIN message m ON m.conversation_id = c.conversation_id
                JOIN product p ON p.product_id = c.product_id
                JOIN app_user sender ON sender.user_id = m.sender_id
                CROSS JOIN viewer v
                WHERE v.user_id IN (c.buyer_id, c.seller_id) AND m.sender_id <> v.user_id
                UNION ALL
                SELECT 'ORDER', h.history_id, h.order_id, p.title, h.new_status, h.created_at,
                       r.history_id IS NULL
            """ + ORDER_EVENTS + """
                UNION ALL
                SELECT 'NOTICE',n.notice_id,n.user_id,n.reason,n.title,n.created_at,n.read_at IS NULL
                FROM moderation_notice n JOIN viewer v ON v.user_id=n.user_id
            )
            SELECT events.*, SUM(unread::int) OVER () AS unread_count
            FROM events
            ORDER BY created_at DESC, kind, event_id DESC
            LIMIT 20
            """;

    public Feed list(Long actor) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(FEED)) {
            statement.setLong(1, actor);
            try (var rows = statement.executeQuery()) {
                List<Event> events = new ArrayList<>();
                long unreadCount = 0;
                while (rows.next()) {
                    unreadCount = rows.getLong("unread_count");
                    events.add(new Event(rows.getString("kind"), rows.getLong("event_id"), rows.getLong("target_id"),
                            rows.getString("product"), rows.getString("detail"),
                            rows.getObject("created_at", LocalDateTime.class), rows.getBoolean("unread")));
                }
                return new Feed(events, unreadCount);
            }
        }
    }

    public void markMessageRead(Long actor, Long id) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            markMessagesRead(connection, actor, id);
        }
    }

    public void markOrderRead(Long actor, Long id) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            markOrdersRead(connection, actor, id);
        }
    }

    public void markNoticeRead(Long actor, Long id) throws SQLException {
        try (var c = DatabaseConnection.getConnection()) {
            markNotice(c,actor,id);
        }
    }

    private void markNotice(Connection c, Long actor, Long id) throws SQLException {
        AdminRepositorySql.update(c,"UPDATE moderation_notice SET read_at=NOW() WHERE user_id=? AND read_at IS NULL AND (CAST(? AS bigint) IS NULL OR notice_id=?)",
                actor,id,id);
    }

    public void markAllRead(Long actor) throws SQLException {
        JdbcUtil.inTransaction(connection -> {
            markNotice(connection, actor, null);
            markMessagesRead(connection, actor, null);
            markOrdersRead(connection, actor, null);
            return null;
        });
    }

    private static void markMessagesRead(Connection connection, Long actor, Long id) throws SQLException {
        String sql = """
                UPDATE message m SET read_at = CURRENT_TIMESTAMP
                FROM conversation c WHERE c.conversation_id = m.conversation_id
                  AND ? IN (c.buyer_id, c.seller_id) AND m.sender_id <> ? AND m.read_at IS NULL
                """ + (id == null ? "" : " AND m.message_id = ?");
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, actor);
            statement.setLong(2, actor);
            if (id != null) statement.setLong(3, id);
            statement.executeUpdate();
        }
    }

    private static void markOrdersRead(Connection connection, Long actor, Long id) throws SQLException {
        String sql = """
                INSERT INTO order_notification_read (history_id, user_id)
                WITH viewer AS (SELECT CAST(? AS BIGINT) AS user_id)
                SELECT h.history_id, v.user_id
                """ + ORDER_EVENTS + " AND r.history_id IS NULL " + (id == null ? "" : " AND h.history_id = ? ") + """
                ON CONFLICT DO NOTHING
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, actor);
            if (id != null) statement.setLong(2, id);
            statement.executeUpdate();
        }
    }
}
