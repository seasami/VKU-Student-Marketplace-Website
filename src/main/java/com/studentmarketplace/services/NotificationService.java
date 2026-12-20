package com.studentmarketplace.services;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import com.studentmarketplace.repositories.NotificationRepository;

@Service
public class NotificationService {
    private final NotificationRepository notifications = new NotificationRepository();

    public record Item(String kind, String id, String title, String product, String path,
                       LocalDateTime createdAt, boolean unread) {}
    public record Inbox(List<Item> items, long unreadCount) {}

    public Inbox list(Long actor) throws SQLException {
        var feed = notifications.list(actor);
        return new Inbox(feed.events().stream().map(NotificationService::toItem).toList(), feed.unreadCount());
    }

    public void markRead(Long actor, String kind, Long id) throws SQLException {
        switch (kind) {
            case "NOTICE" -> notifications.markNoticeRead(actor,id);
            case "MESSAGE" -> notifications.markMessageRead(actor, id);
            case "ORDER" -> notifications.markOrderRead(actor, id);
            default -> throw new IllegalArgumentException("Loại thông báo không hợp lệ.");
        }
    }

    public void markAllRead(Long actor) throws SQLException {
        notifications.markAllRead(actor);
    }

    private static Item toItem(NotificationRepository.Event event) {
        if ("NOTICE".equals(event.kind())) {
            String prefix = "Bổ sung bằng chứng đơn #";
            String path = event.detail().startsWith(prefix) ? "/marketplace/orders/" + event.detail().substring(prefix.length()) : "/marketplace/support";
            return new Item(event.kind(),Long.toString(event.id()),event.detail(),event.product(),
                    path,event.createdAt(),event.unread());
        }
        boolean message = "MESSAGE".equals(event.kind());
        String title = message ? event.detail() + " đã gửi tin nhắn" : switch (event.detail()) {
            case "PENDING_SELLER" -> "Có yêu cầu mua mới";
            case "PENDING_PAYMENT" -> "Yêu cầu mua đã được chấp nhận";
            case "REJECTED" -> "Yêu cầu mua đã bị từ chối";
            case "CANCELLED" -> "Giao dịch đã bị hủy";
            case "AWAITING_CONFIRMATION" -> "Giao dịch đang chờ xác nhận giao nhận";
            case "COMPLETED" -> "Giao dịch đã hoàn tất";
            case "DISPUTED" -> "Giao dịch đang có tranh chấp";
            case "EXPIRED" -> "Giao dịch đã hết hạn";
            default -> throw new IllegalStateException("Trạng thái thông báo giao dịch không hợp lệ.");
        };
        String path = message ? "/marketplace/messages?conversation=" + event.targetId()
                : "/marketplace/orders/" + event.targetId();
        return new Item(event.kind(), Long.toString(event.id()), title, event.product(), path, event.createdAt(), event.unread());
    }
}
