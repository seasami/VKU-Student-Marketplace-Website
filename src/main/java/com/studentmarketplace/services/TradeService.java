package com.studentmarketplace.services;

import static com.studentmarketplace.utilities.JdbcUtil.inTransaction;
import static com.studentmarketplace.repositories.AdminRepositorySql.audit;
import static com.studentmarketplace.repositories.AdminRepositorySql.update;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.studentmarketplace.models.MarketOrder;
import com.studentmarketplace.models.Message;
import com.studentmarketplace.models.OrderStatusHistory;
import com.studentmarketplace.models.Review;
import com.studentmarketplace.repositories.CartRepository;
import com.studentmarketplace.repositories.ConversationRepository;
import com.studentmarketplace.repositories.MarketOrderRepository;
import com.studentmarketplace.repositories.MessageRepository;
import com.studentmarketplace.repositories.OrderStatusHistoryRepository;
import com.studentmarketplace.repositories.ProductRepository;
import com.studentmarketplace.repositories.ReviewRepository;
import com.studentmarketplace.utilities.ValidationUtil;

@Service
public class TradeService {
    private static final Set<String> TERMINAL = Set.of("COMPLETED", "CANCELLED", "REJECTED", "EXPIRED");
    private final MarketOrderRepository orders = new MarketOrderRepository();
    private final ProductRepository products = new ProductRepository();
    private final ConversationRepository conversations = new ConversationRepository();
    private final MessageRepository messages = new MessageRepository();
    private final OrderStatusHistoryRepository history = new OrderStatusHistoryRepository();
    private final ReviewRepository reviews = new ReviewRepository();
    private final CartRepository cart = new CartRepository();
    private final SimulatedPaymentService payments;
    private final WalletService wallet;

    private final int paymentMinutes;

    public TradeService(SimulatedPaymentService payments, WalletService wallet,
                        @Value("${marketplace.payment-minutes}") int minutes) {
        if (minutes < 1) throw new IllegalArgumentException("marketplace.payment-minutes");
        paymentMinutes = minutes;
        this.payments = payments;
        this.wallet = wallet;
    }

    public record OrderView(String id, String productId, String title, String counterparty, String role, String status,
                            String paymentMethod, int quantity, BigDecimal amount, LocalDateTime createdAt, LocalDateTime paymentDueAt,
                            boolean reviewed, MarketOrderRepository.WrittenReview writtenReview) {}
    public record Event(String status, String note, LocalDateTime at) {}
    public record ChatMessage(String id, String body, boolean hasImage, boolean mine, LocalDateTime at) {}
    public record Rating(String id, int score, String comment) {}
    public record Detail(OrderView order, List<Event> history, List<ChatMessage> messages, Rating rating, Rating receivedRating,
                         boolean canMessage, List<String> actions, boolean buyerConfirmed, boolean sellerConfirmed,
                         SimulatedPaymentService.PaymentView payment) {}

    public static class OrderNotFoundException extends RuntimeException {
        public OrderNotFoundException() {
            super("Không tìm thấy giao dịch.");
        }
    }

    public List<OrderView> list(Long actor) throws SQLException {
        return orders.listForParty(actor).stream().map(row -> view(row, actor)).toList();
    }

    public Long create(Long buyer, Long productId, Integer quantity, String method) throws SQLException {
        return inTransaction(connection -> create(connection, buyer, productId, quantity, method));
    }

    public Long createFromCart(Long buyer, Long productId, String method) throws SQLException {
        return inTransaction(connection -> {
            int quantity = cart.lockQuantity(connection, buyer, productId)
                    .orElseThrow(() -> new AdministrationService.ItemNotFoundException("Tin không có trong giỏ hàng."));
            Long id = create(connection, buyer, productId, quantity, method);
            cart.delete(connection, buyer, productId);
            return id;
        });
    }

    private Long create(Connection connection, Long buyer, Long productId, Integer quantity, String method)
            throws SQLException {
        if (quantity == null || quantity < 1) {
            throw new IllegalArgumentException("Số lượng mua phải ít nhất là 1.");
        }
        ValidationUtil.oneOf(method, "Phương thức thanh toán", "COD", "BANK_TRANSFER");
        var listing = products.findAvailableListing(connection, productId)
                .orElseThrow(SellerListingService.ListingNotFoundException::new);
        var product = listing.product();
        if (buyer.equals(product.getSellerId())) {
            throw new IllegalArgumentException("Bạn không thể đặt mua tin của chính mình.");
        }
        if (quantity > product.getStockQuantity()) {
            throw new IllegalArgumentException("Số lượng mua vượt quá số lượng còn lại.");
        }
        Long id = orders.insert(connection,
                new MarketOrder(productId, buyer, product.getSellerId(), method, quantity, null, null));
        MarketOrder order = orders.lockOrder(connection, id).orElseThrow(OrderNotFoundException::new);
        conversations.ensureForOrder(connection, order);
        record(connection, id, buyer, null, "PENDING_SELLER", null);
        return id;
    }

    public Detail detail(Long actor, Long id) throws SQLException {
        var row = orders.findForParty(id, actor).orElseThrow(OrderNotFoundException::new);
        MarketOrder order = row.order();
        var events = history.findByOrderId(id).stream()
                .map(event -> new Event(event.getNewStatus(), event.getNote(), event.getCreatedAt())).toList();
        var thread = conversations.findForOrder(order);
        var chat = thread.isEmpty() ? List.<ChatMessage>of() :
                messages.findByConversationId(thread.get().getConversationId()).stream()
                        .map(message -> new ChatMessage(message.getMessageId().toString(), message.getBody(), message.hasImage(),
                                actor.equals(message.getSenderId()), message.getSentAt()))
                        .toList();
        var ratings = reviews.findByOrderId(id);
        Rating rating = ratings.stream().filter(review -> actor.equals(review.getReviewerId()))
                .map(TradeService::ratingView).findFirst().orElse(null);
        Rating receivedRating = ratings.stream().filter(review -> actor.equals(review.getRevieweeId()))
                .map(TradeService::ratingView).findFirst().orElse(null);
        boolean canMessage = !TERMINAL.contains(order.getStatus()) && thread.map(c -> "OPEN".equals(c.getStatus())).orElse(true);
        var actions = new ArrayList<>(actions(order, actor));
        if (rating == null && "COMPLETED".equals(order.getStatus()) && !reviews.hasReviewed(id, actor)) {
            actions.add("REVIEW");
        }
        return new Detail(view(row, actor), events, chat, rating, receivedRating, canMessage, actions,
                order.getBuyerConfirmedAt() != null, order.getSellerConfirmedAt() != null,
                "BANK_TRANSFER".equals(order.getPaymentMethod()) ? payments.detail(id) : null);
    }

    public SimulatedPaymentService.IssuedCode issuePaymentCode(Long buyer, Long id) throws SQLException {
        return inTransaction(connection -> {
            MarketOrder order = lockForParty(connection, id, buyer);
            if (!buyer.equals(order.getBuyerId())) throw new SecurityException("Chỉ người mua được tạo mã.");
            return payments.issue(connection, order);
        });
    }

    public record Decision(String disputeId, String action, String note, Boolean returned) {}

    public void dispute(Long actor, Long id, String reason, String evidence) throws SQLException {
        ValidationUtil.requireText(reason, "Lý do tranh chấp", 500);
        ValidationUtil.requireText(evidence, "Bằng chứng", 4000);
        inTransaction(c -> {
            lockForParty(c, id, actor);
            requireChanged(update(c, """
                    UPDATE market_order SET status='DISPUTED'
                    WHERE order_id=? AND status='AWAITING_CONFIRMATION' AND paid_at IS NOT NULL
                    """, id));
            update(c, "INSERT INTO order_dispute(order_id,opened_by,reason,evidence) VALUES (?,?,?,?)",
                    id,actor,reason.strip(),evidence.strip());
            record(c,id,actor,"AWAITING_CONFIRMATION","DISPUTED",reason.strip());
            return null;
        });
    }

    public void resolve(Long admin, Long id, Decision input) throws SQLException {
        ValidationUtil.requireText(input.note(), "Kết quả phân xử", 450);
        boolean returned = Boolean.TRUE.equals(input.returned());
        Long disputeId = ValidationUtil.parseId(input.disputeId());
        ValidationUtil.oneOf(input.action(), "Quyết định", "REFUND", "COD_RETURN", "DISMISS", "COMPLETE");
        inTransaction(c -> {
            MarketOrder order = orders.lockOrder(c,id).orElseThrow(OrderNotFoundException::new);
            if (!"DISPUTED".equals(order.getStatus())) throw new IllegalStateException("Đơn không còn tranh chấp.");
            boolean refund = "REFUND".equals(input.action());
            boolean cancel = refund || "COD_RETURN".equals(input.action());
            if (cancel && refund != "BANK_TRANSFER".equals(order.getPaymentMethod())) {
                throw new IllegalArgumentException("Phương thức hoàn trả không phù hợp.");
            }
            if (!cancel && returned) throw new IllegalArgumentException("Chỉ hoàn kho khi hủy giao dịch.");
            requireChanged(update(c, """
                    UPDATE order_dispute SET decision=?,decided_by=?,resolution=?,returned=?,decided_at=NOW()
                    WHERE order_id=? AND dispute_id=? AND decision IS NULL
                    """,input.action(),admin,input.note(),returned,id,disputeId));
            String next;
            if (cancel) {
                if (refund) requireChanged(update(c, """
                        UPDATE payment_detail SET status='REFUNDED' WHERE order_id=? AND status='PAID'
                        """,id));
                if (returned) update(c, """
                        UPDATE product p JOIN market_order o USING(product_id)
                        SET p.stock_quantity=p.stock_quantity+o.quantity
                        WHERE o.order_id=? AND o.stock_reserved_on_accept=TRUE
                        """,id);
                next = "CANCELLED";
                requireChanged(update(c, """
                        UPDATE market_order SET status='CANCELLED',cancelled_at=NOW(),cancel_reason=? WHERE order_id=?
                        """,input.note(),id));
            } else if ("COMPLETE".equals(input.action())) {
                next = "COMPLETED";
                requireChanged(update(c, """
                        UPDATE market_order SET status='COMPLETED',completed_at=NOW(),
                        completed_by_admin=? WHERE order_id=?
                        """,admin,id));
                wallet.creditCompletedOrder(c,order);
            } else {
                next = "AWAITING_CONFIRMATION";
                requireChanged(update(c,"UPDATE market_order SET status='AWAITING_CONFIRMATION' WHERE order_id=?",id));
            }
            String outcome = switch (input.action()) {
                case "REFUND" -> "Hoàn chuyển khoản mô phỏng";
                case "COD_RETURN" -> "Đối soát COD ngoài hệ thống";
                case "COMPLETE" -> "Quản trị viên phân xử hoàn tất";
                default -> "Bác tranh chấp";
            };
            String note = outcome + " · " + input.note();
            record(c,id,admin,"DISPUTED",next,note);
            audit(c,admin,"DISPUTE_" + input.action(),id,"#" + disputeId + " · " + note + (returned ? " · Đã nhận lại hàng" : ""));
            return null;
        });
    }

    void expire(Long id) throws SQLException {
        inTransaction(connection -> {
            if (orders.lockOrder(connection, id).isPresent() && orders.expire(connection, id)) {
                payments.invalidate(connection, id);
                record(connection, id, null, "PENDING_PAYMENT", "EXPIRED", "Hết hạn thanh toán");
            }
            return null;
        });
    }

    public void act(Long actor, Long id, String action, String reason, String paymentCode) throws SQLException {
        ValidationUtil.oneOf(action, "Thao tác", "ACCEPT", "REJECT", "CANCEL", "PAY", "START_CONFIRMATION", "CONFIRM");
        String cancelReason = optionalText(reason, "Lý do hủy", 500);
        inTransaction(connection -> {
            MarketOrder order = lockForParty(connection, id, actor);
            if (!actions(order, actor).contains(action)) {
                throw new IllegalStateException("Vai trò hoặc trạng thái hiện tại không cho phép thao tác này.");
            }
            String old = order.getStatus();
            switch (action) {
                case "ACCEPT" -> {
                    if (!orders.acceptOrder(connection, id, actor, paymentMinutes)) {
                        throw new IllegalStateException("Tin không còn bán hoặc không đủ hàng để chấp nhận.");
                    }
                    record(connection, id, actor, old, "PENDING_PAYMENT", null);
                }
                case "REJECT" -> {
                    requireChanged(orders.rejectOrder(connection, id, actor));
                    record(connection, id, actor, old, "REJECTED", null);
                }
                case "CANCEL" -> {
                    if (!orders.cancelOrder(connection, id, actor, cancelReason)) {
                        throw new IllegalStateException("Đơn đã thay đổi trạng thái và không thể hủy.");
                    }
                    payments.invalidate(connection, id);
                    record(connection, id, actor, old, "CANCELLED", cancelReason);
                }
                case "PAY" -> {
                    SimulatedPaymentService.requireTimeRemaining(connection, order);
                    if ("BANK_TRANSFER".equals(order.getPaymentMethod())) {
                        payments.confirm(connection, order, paymentCode);
                    }
                    requireChanged(orders.simulatePayment(connection, id, actor));
                    String paid = "COD".equals(order.getPaymentMethod()) ? "PAID_COD" : "PAID_BANK_TRANSFER";
                    record(connection, id, actor, old, paid, "Thanh toán mô phỏng");
                    requireChanged(orders.startConfirmation(connection, id, actor));
                    record(connection, id, actor, paid, "AWAITING_CONFIRMATION", null);
                }
                case "START_CONFIRMATION" -> {
                    requireChanged(orders.startConfirmation(connection, id, actor));
                    record(connection, id, actor, old, "AWAITING_CONFIRMATION", null);
                }
                case "CONFIRM" -> {
                    boolean buyer = actor.equals(order.getBuyerId());
                    requireChanged(buyer ? orders.buyerConfirm(connection, id, actor) : orders.sellerConfirm(connection, id, actor));
                    boolean completed = orders.completeOrder(connection, id) == 1;
                    if (completed) wallet.creditCompletedOrder(connection, order);
                    record(connection, id, actor, old, completed ? "COMPLETED" : old,
                            buyer ? "Người mua đã xác nhận nhận hàng" : "Người bán đã xác nhận giao hàng");
                }
                default -> throw new IllegalArgumentException("Thao tác không hợp lệ.");
            }
            return null;
        });
    }

    public void sendMessage(Long actor, Long id, String body) throws SQLException {
        ValidationUtil.requireText(body, "Tin nhắn", 2000);
        inTransaction(connection -> {
            MarketOrder order = lockForParty(connection, id, actor);
            if (TERMINAL.contains(order.getStatus())) {
                throw new IllegalStateException("Giao dịch đã kết thúc. Bạn vẫn có thể xem tin nhắn cũ.");
            }
            conversations.ensureForOrder(connection, order);
            var conversation = conversations.findForOrder(connection, order).orElseThrow(OrderNotFoundException::new);
            if (!"OPEN".equals(conversation.getStatus())) {
                throw new IllegalStateException("Cuộc trò chuyện đã đóng.");
            }
            messages.insert(connection, new Message(conversation.getConversationId(), order.getBuyerId(),
                    order.getSellerId(), actor, body.strip()));
            return null;
        });
    }

    public void review(Long actor, Long id, Integer stars, String text) throws SQLException {
        if (stars == null || stars < 1 || stars > 5) {
            throw new IllegalArgumentException("Điểm đánh giá phải từ 1 đến 5 sao.");
        }
        String comment = optionalText(text, "Nhận xét", 1000);
        inTransaction(connection -> {
            MarketOrder order = lockForParty(connection, id, actor);
            if (!"COMPLETED".equals(order.getStatus())) {
                throw new IllegalStateException("Chỉ được đánh giá sau khi giao dịch hoàn tất.");
            }
            try {
                Long recipient = actor.equals(order.getBuyerId()) ? order.getSellerId() : order.getBuyerId();
                reviews.insert(connection, new Review(id, order.getBuyerId(), order.getSellerId(),
                        actor, recipient, stars, comment));
            } catch (SQLException exception) {
                if (exception.getErrorCode() == 1062) {
                    throw new IllegalStateException("Bạn đã đánh giá đơn này rồi.", exception);
                }
                throw exception;
            }
            return null;
        });
    }

    private MarketOrder lockForParty(Connection connection, Long id, Long actor) throws SQLException {
        return orders.lockOrder(connection, id)
                .filter(order -> actor.equals(order.getBuyerId()) || actor.equals(order.getSellerId()))
                .orElseThrow(OrderNotFoundException::new);
    }

    private static List<String> actions(MarketOrder order, Long actor) {
        boolean buyer = actor.equals(order.getBuyerId());
        return switch (order.getStatus()) {
            case "PENDING_SELLER" -> buyer ? List.of("CANCEL") : List.of("ACCEPT", "REJECT", "CANCEL");
            case "PENDING_PAYMENT" -> buyer ? List.of("PAY", "CANCEL") : List.of("CANCEL");
            case "PAID_COD", "PAID_BANK_TRANSFER" -> buyer ? List.of("START_CONFIRMATION") : List.of();
            case "AWAITING_CONFIRMATION" -> (buyer ? order.getBuyerConfirmedAt() : order.getSellerConfirmedAt()) == null
                    ? List.of("CONFIRM") : List.of();
            default -> List.of();
        };
    }

    private static OrderView view(MarketOrderRepository.ListedOrder row, Long actor) {
        MarketOrder order = row.order();
        return new OrderView(order.getOrderId().toString(), order.getProductId().toString(), row.productTitle(),
                row.counterparty(), actor.equals(order.getBuyerId()) ? "BUYER" : "SELLER", order.getStatus(),
                order.getPaymentMethod(), order.getQuantity(), order.getItemAmount(), order.getCreatedAt(), order.getPaymentDueAt(),
                row.reviewed(), row.writtenReview());
    }

    private static Rating ratingView(Review review) {
        return new Rating(review.getReviewId().toString(), review.getRating(), review.getComment());
    }

    private void record(Connection connection, Long id, Long actor, String previous, String status, String note) throws SQLException {
        history.insert(connection, new OrderStatusHistory(id, actor, previous, status, note));
    }

    private static String optionalText(String value, String label, int max) {
        if (value == null || value.isBlank()) return null;
        String stripped = value.strip();
        ValidationUtil.requireText(stripped, label, max);
        return stripped;
    }

    private static void requireChanged(int rows) {
        if (rows != 1) throw new IllegalStateException("Trạng thái giao dịch đã thay đổi. Hãy tải lại trang.");
    }

}
