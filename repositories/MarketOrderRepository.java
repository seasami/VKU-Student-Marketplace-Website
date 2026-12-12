package repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import models.MarketOrder;

public class MarketOrderRepository {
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
        String sql = "INSERT INTO market_order (product_id, buyer_id, seller_id, payment_method, quantity, unit_price, item_amount) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, marketOrder.getProductId());
            statement.setLong(2, marketOrder.getBuyerId());
            statement.setLong(3, marketOrder.getSellerId());
            statement.setString(4, marketOrder.getPaymentMethod());
            statement.setInt(5, marketOrder.getQuantity());
            statement.setBigDecimal(6, marketOrder.getUnitPrice());
            statement.setBigDecimal(7, marketOrder.getItemAmount());
            int affectedRows = statement.executeUpdate();
            if (affectedRows == 0) {
                throw new SQLException("Tạo đơn hàng thất bại.");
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

    public int acceptOrder(Long orderId) throws SQLException {
        String sql = "UPDATE market_order SET status = 'PENDING_PAYMENT', accepted_at = CURRENT_TIMESTAMP WHERE order_id = ? AND status = 'PENDING_SELLER'";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            return statement.executeUpdate();
        }
    }

    public int confirmCodPayment(Long orderId) throws SQLException {
        String sql = "UPDATE market_order SET status = 'PAID_COD', paid_at = CURRENT_TIMESTAMP WHERE order_id = ? AND payment_method = 'COD' AND status = 'PENDING_PAYMENT' AND paid_at IS NULL";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            return statement.executeUpdate();
        }
    }

    public int rejectOrder(Long orderId) throws SQLException {
        String sql = "UPDATE market_order SET status = 'REJECTED' WHERE order_id = ? AND status = 'PENDING_SELLER'";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            return statement.executeUpdate();
        }
    }

    public int cancelOrder(Long orderId, String cancelReason) throws SQLException {
        String sql = "UPDATE market_order SET status = 'CANCELLED', cancelled_at = CURRENT_TIMESTAMP, cancel_reason = ? WHERE order_id = ? AND status IN ('PENDING_SELLER', 'PENDING_PAYMENT', 'AWAITING_CONFIRMATION') AND cancelled_at IS NULL";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, cancelReason);
            statement.setLong(2, orderId);
            return statement.executeUpdate();
        }
    }

    public int buyerConfirm(Long orderId) throws SQLException {
        String sql = "UPDATE market_order SET buyer_confirmed_at = CURRENT_TIMESTAMP WHERE order_id = ? AND status = 'AWAITING_CONFIRMATION' AND buyer_confirmed_at IS NULL";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            return statement.executeUpdate();
        }
    }

    public int sellerConfirm(Long orderId) throws SQLException {
        String sql = "UPDATE market_order SET seller_confirmed_at = CURRENT_TIMESTAMP WHERE order_id = ? AND status = 'AWAITING_CONFIRMATION' AND seller_confirmed_at IS NULL";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            return statement.executeUpdate();
        }
    }

    public int completeOrder(Long orderId) throws SQLException {
        String sql = "UPDATE market_order SET status = 'COMPLETED', completed_at = CURRENT_TIMESTAMP WHERE order_id = ? AND status = 'AWAITING_CONFIRMATION' AND buyer_confirmed_at IS NOT NULL AND seller_confirmed_at IS NOT NULL";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            return statement.executeUpdate();
        }
    }

    public int updateStatus(Long orderId, String currentStatus, String newStatus) throws SQLException {
        String sql = "UPDATE market_order SET status = ? WHERE order_id = ? and status = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, newStatus);
            statement.setLong(2, orderId);
            statement.setString(3, currentStatus);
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