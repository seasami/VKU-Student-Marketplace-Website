package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studentmarketplace.models.MarketOrder;

public class MarketOrderRepository {
    public record WrittenReview(int score, String comment, LocalDateTime createdAt) {}
    public record ListedOrder(MarketOrder order, String productTitle, String counterparty,
                              boolean reviewed, WrittenReview writtenReview) {}

    private static final String PARTY_ORDERS = """
                SELECT mo.*, p.title AS product_title, other.username AS counterparty,
                       r.review_id, r.hidden AS review_hidden, r.rating, r.comment, r.created_at AS reviewed_at
                FROM market_order mo JOIN product p ON p.product_id = mo.product_id
                JOIN user other ON other.user_id = IF(mo.buyer_id = ?, mo.seller_id, mo.buyer_id)
                LEFT JOIN review r ON r.order_id = mo.order_id AND r.reviewer_id = ?
                WHERE ? IN (mo.buyer_id, mo.seller_id)
                """;

    private ListedOrder listedOrder(ResultSet rows) throws SQLException {
        boolean reviewed = rows.getObject("review_id") != null;
        WrittenReview written = reviewed && !rows.getBoolean("review_hidden")
                ? new WrittenReview(rows.getInt("rating"), rows.getString("comment"),
                        rows.getTimestamp("reviewed_at").toLocalDateTime()) : null;
        return new ListedOrder(mapMarketOrder(rows), rows.getString("product_title"),
                rows.getString("counterparty"), reviewed, written);
    }

    public List<ListedOrder> listForParty(Long userId) throws SQLException {
        String sql = PARTY_ORDERS + " ORDER BY mo.created_at DESC, mo.order_id DESC";
        List<ListedOrder> result = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, userId);
            statement.setLong(3, userId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    result.add(listedOrder(rows));
                }
            }
        }
        return result;
    }

    public Optional<ListedOrder> findForParty(Long id, Long userId) throws SQLException {
        String sql = PARTY_ORDERS + " AND mo.order_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, userId);
            statement.setLong(3, userId);
            statement.setLong(4, id);
            try (ResultSet row = statement.executeQuery()) {
                return row.next() ? Optional.of(listedOrder(row)) : Optional.empty();
            }
        }
    }

    public Optional<MarketOrder> lockOrder(Connection connection, Long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM market_order WHERE order_id = ? FOR UPDATE")) {
            statement.setLong(1, id);
            try (ResultSet row = statement.executeQuery()) {
                return row.next() ? Optional.of(mapMarketOrder(row)) : Optional.empty();
            }
        }
    }

    public List<MarketOrder> all() throws SQLException {
        String sql = "SELECT * FROM market_order";
        List<MarketOrder> marketOrders = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                marketOrders.add(mapMarketOrder(resultSet));
            }
        }
        return marketOrders;
    }

    public Optional<MarketOrder> findById(Long id) throws SQLException {
        String sql = "SELECT * FROM market_order WHERE order_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapMarketOrder(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public List<MarketOrder> findByBuyerId(Long buyerId) throws SQLException {
        String sql = "SELECT * FROM market_order WHERE buyer_id = ?";
        List<MarketOrder> marketOrders = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, buyerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    marketOrders.add(mapMarketOrder(resultSet));
                }
            }
        }
        return marketOrders;
    }

    public List<MarketOrder> findBySellerId(Long sellerId) throws SQLException {
        String sql = "SELECT * FROM market_order WHERE seller_id = ?";
        List<MarketOrder> marketOrders = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, sellerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    marketOrders.add(mapMarketOrder(resultSet));
                }
            }
        }
        return marketOrders;
    }

    public Long insert(MarketOrder marketOrder) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return insert(connection, marketOrder);
        }
    }

    public Long insert(Connection connection, MarketOrder marketOrder) throws SQLException {
        String sql = """
                INSERT INTO market_order
                    (product_id, buyer_id, seller_id, payment_method, quantity, unit_price, item_amount)
                SELECT p.product_id, ?, p.seller_id, ?, ?, p.price, p.price * ?
                FROM product AS p
                JOIN category c ON c.category_id = p.category_id AND c.status = 'ACTIVE'
                JOIN user seller ON seller.user_id = p.seller_id AND seller.status = 'ACTIVE'
                WHERE p.product_id = ?
                  AND p.status = 'ACTIVE'
                  AND p.seller_id <> ?
                  AND ? > 0
                  AND p.stock_quantity >= ?
                  AND p.price * ? <= 9999999999.99
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, marketOrder.getBuyerId());
            statement.setString(2, marketOrder.getPaymentMethod());
            statement.setInt(3, marketOrder.getQuantity());
            statement.setInt(4, marketOrder.getQuantity());
            statement.setLong(5, marketOrder.getProductId());
            statement.setLong(6, marketOrder.getBuyerId());
            statement.setInt(7, marketOrder.getQuantity());
            statement.setInt(8, marketOrder.getQuantity());
            statement.setInt(9, marketOrder.getQuantity());
            int affectedRows = statement.executeUpdate();
            if (affectedRows == 0) {
                throw new IllegalStateException("Tin không còn bán, không đủ số lượng hoặc tổng giá vượt giới hạn.");
            }
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                } else {
                    throw new SQLException("Tạo đơn hàng thất bại. Không nhận được ID.");
                }
            }
        }
    }

    public List<Long> overdue() throws SQLException {
        try (var connection = DatabaseConnection.getConnection();
             var statement = connection.prepareStatement("""
                     SELECT order_id FROM market_order WHERE status='PENDING_PAYMENT'
                     AND payment_due_at <= NOW() AND paid_at IS NULL
                     ORDER BY payment_due_at, order_id LIMIT 100
                     """);
             var rows = statement.executeQuery()) {
            List<Long> ids = new ArrayList<>();
            while (rows.next()) ids.add(rows.getLong(1));
            return ids;
        }
    }

    public boolean expire(Connection connection, Long id) throws SQLException {
        try (var statement = connection.prepareStatement("""
                UPDATE market_order mo JOIN product p ON p.product_id = mo.product_id
                SET mo.status = 'EXPIRED',
                    p.stock_quantity = p.stock_quantity + IF(mo.stock_reserved_on_accept, mo.quantity, 0)
                WHERE mo.order_id = ? AND mo.status = 'PENDING_PAYMENT'
                  AND mo.paid_at IS NULL AND mo.payment_due_at <= NOW()
                """)) {
            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        }
    }

    public boolean acceptOrder(Connection connection, Long orderId, Long sellerId, int minutes) throws SQLException {
        String sql = """
                UPDATE market_order AS mo
                JOIN product AS p ON p.product_id = mo.product_id
                SET mo.status = 'PENDING_PAYMENT',
                    mo.accepted_at = CURRENT_TIMESTAMP,
                    mo.payment_due_at = NOW() + INTERVAL ? MINUTE,
                    mo.stock_reserved_on_accept = TRUE,
                    p.stock_quantity = p.stock_quantity - mo.quantity
                WHERE mo.order_id = ?
                  AND mo.seller_id = ?
                  AND mo.status = 'PENDING_SELLER'
                  AND p.status = 'ACTIVE'
                  AND EXISTS (SELECT 1 FROM category c WHERE c.category_id = p.category_id AND c.status = 'ACTIVE')
                  AND p.stock_quantity >= mo.quantity
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, minutes);
            statement.setLong(2, orderId);
            statement.setLong(3, sellerId);
            return statement.executeUpdate() > 0;
        }
    }

    public int confirmCodPayment(Long orderId, Long buyerId) throws SQLException {
        String sql = "UPDATE market_order SET status = 'PAID_COD', paid_at = CURRENT_TIMESTAMP WHERE order_id = ? AND buyer_id = ? AND payment_method = 'COD' AND status = 'PENDING_PAYMENT' AND paid_at IS NULL AND payment_due_at > NOW()";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            statement.setLong(2, buyerId);
            return statement.executeUpdate();
        }
    }

    public int rejectOrder(Long orderId, Long sellerId) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return rejectOrder(connection, orderId, sellerId);
        }
    }

    public int rejectOrder(Connection connection, Long orderId, Long sellerId) throws SQLException {
        String sql = "UPDATE market_order SET status = 'REJECTED' WHERE order_id = ? AND seller_id = ? AND status = 'PENDING_SELLER'";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            statement.setLong(2, sellerId);
            return statement.executeUpdate();
        }
    }

    public boolean cancelOrder(Long orderId, Long actorId, String cancelReason) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return cancelOrder(connection, orderId, actorId, cancelReason);
        }
    }

    public boolean cancelOrder(Connection connection, Long orderId, Long actorId, String cancelReason) throws SQLException {
        String sql = """
                UPDATE market_order AS mo
                JOIN product AS p ON p.product_id = mo.product_id
                SET mo.status = 'CANCELLED',
                    mo.cancelled_at = CURRENT_TIMESTAMP,
                    mo.cancel_reason = ?,
                    p.stock_quantity = p.stock_quantity
                        + CASE WHEN mo.stock_reserved_on_accept THEN mo.quantity ELSE 0 END
                WHERE mo.order_id = ?
                  AND ? IN (mo.buyer_id, mo.seller_id)
                  AND mo.status IN ('PENDING_SELLER', 'PENDING_PAYMENT')
                  AND mo.paid_at IS NULL
                  AND mo.cancelled_at IS NULL
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, cancelReason);
            statement.setLong(2, orderId);
            statement.setLong(3, actorId);
            return statement.executeUpdate() > 0;
        }
    }

    public int buyerConfirm(Long orderId, Long buyerId) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return buyerConfirm(connection, orderId, buyerId);
        }
    }

    public int buyerConfirm(Connection connection, Long orderId, Long buyerId) throws SQLException {
        String sql = "UPDATE market_order SET buyer_confirmed_at = CURRENT_TIMESTAMP WHERE order_id = ? AND buyer_id = ? AND status = 'AWAITING_CONFIRMATION' AND buyer_confirmed_at IS NULL";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            statement.setLong(2, buyerId);
            return statement.executeUpdate();
        }
    }

    public int sellerConfirm(Long orderId, Long sellerId) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return sellerConfirm(connection, orderId, sellerId);
        }
    }

    public int sellerConfirm(Connection connection, Long orderId, Long sellerId) throws SQLException {
        String sql = "UPDATE market_order SET seller_confirmed_at = CURRENT_TIMESTAMP WHERE order_id = ? AND seller_id = ? AND status = 'AWAITING_CONFIRMATION' AND seller_confirmed_at IS NULL";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            statement.setLong(2, sellerId);
            return statement.executeUpdate();
        }
    }

    public int completeOrder(Long orderId) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return completeOrder(connection, orderId);
        }
    }

    public int completeOrder(Connection connection, Long orderId) throws SQLException {
        String sql = "UPDATE market_order SET status = 'COMPLETED', completed_at = CURRENT_TIMESTAMP WHERE order_id = ? AND status = 'AWAITING_CONFIRMATION' AND buyer_confirmed_at IS NOT NULL AND seller_confirmed_at IS NOT NULL";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            return statement.executeUpdate();
        }
    }

    public int startConfirmation(Long orderId, Long buyerId) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            return startConfirmation(connection, orderId, buyerId);
        }
    }

    public int startConfirmation(Connection connection, Long orderId, Long buyerId) throws SQLException {
        String sql = """
                UPDATE market_order
                SET status = 'AWAITING_CONFIRMATION'
                WHERE order_id = ?
                  AND buyer_id = ?
                  AND status IN ('PAID_COD', 'PAID_BANK_TRANSFER')
                  AND paid_at IS NOT NULL
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            statement.setLong(2, buyerId);
            return statement.executeUpdate();
        }
    }

    public int simulatePayment(Connection connection, Long id, Long buyerId) throws SQLException {
        String sql = """
                UPDATE market_order
                SET status = IF(payment_method = 'COD', 'PAID_COD', 'PAID_BANK_TRANSFER'), paid_at = CURRENT_TIMESTAMP
                WHERE order_id = ? AND buyer_id = ? AND status = 'PENDING_PAYMENT' AND paid_at IS NULL AND payment_due_at > NOW()
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.setLong(2, buyerId);
            return statement.executeUpdate();
        }
    }

    private MarketOrder mapMarketOrder(ResultSet resultSet) throws SQLException {
        LocalDateTime acceptedAt = resultSet.getObject("accepted_at", LocalDateTime.class);
        LocalDateTime paidAt = resultSet.getObject("paid_at", LocalDateTime.class);
        LocalDateTime buyerConfirmedAt = resultSet.getObject("buyer_confirmed_at", LocalDateTime.class);
        LocalDateTime sellerConfirmedAt = resultSet.getObject("seller_confirmed_at", LocalDateTime.class);
        LocalDateTime completedAt = resultSet.getObject("completed_at", LocalDateTime.class);
        LocalDateTime cancelledAt = resultSet.getObject("cancelled_at", LocalDateTime.class);
        String cancelReason = resultSet.getString("cancel_reason");
        return new MarketOrder(
                resultSet.getLong("order_id"),
                resultSet.getLong("product_id"),
                resultSet.getLong("buyer_id"),
                resultSet.getLong("seller_id"),
                resultSet.getString("status"),
                resultSet.getString("payment_method"),
                resultSet.getInt("quantity"),
                resultSet.getBigDecimal("unit_price"),
                resultSet.getBigDecimal("item_amount"), 
                acceptedAt,
                resultSet.getObject("payment_due_at", LocalDateTime.class),
                paidAt,
                buyerConfirmedAt,
                sellerConfirmedAt,
                completedAt,
                cancelledAt,
                cancelReason,
                resultSet.getTimestamp("created_at").toLocalDateTime(),
                resultSet.getTimestamp("updated_at").toLocalDateTime()
        );
    }
}
