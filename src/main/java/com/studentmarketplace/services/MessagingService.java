package com.studentmarketplace.services;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import com.studentmarketplace.repositories.ConversationRepository;
import com.studentmarketplace.repositories.ConversationRepository.ConversationSummary;
import com.studentmarketplace.repositories.MessageRepository;
import com.studentmarketplace.repositories.ProductRepository;
import com.studentmarketplace.utilities.ValidationUtil;

@Service
public class MessagingService {
    private final ConversationRepository conversations = new ConversationRepository();
    private final MessageRepository messages = new MessageRepository();
    private final ProductRepository products = new ProductRepository();

    public record ThreadView(String id, String title, String counterparty, boolean canMessage, long unreadCount) {}
    public record MessageView(String id, String body, boolean mine, LocalDateTime sentAt) {}
    public record Detail(ThreadView thread, List<MessageView> messages) {}

    public static class ConversationNotFoundException extends RuntimeException {
        public ConversationNotFoundException() {
            super("Không tìm thấy cuộc trò chuyện.");
        }
    }

    public Long start(Long buyer, Long productId) throws SQLException {
        var listing = products.findAvailableListing(productId).orElseThrow(SellerListingService.ListingNotFoundException::new);
        Long seller = listing.product().getSellerId();
        if (buyer.equals(seller)) {
            throw new IllegalArgumentException("Bạn không thể nhắn tin cho chính mình.");
        }
        return conversations.start(productId, buyer, seller);
    }

    public List<ThreadView> list(Long actor) throws SQLException {
        return conversations.listForParticipant(actor).stream().map(MessagingService::view).toList();
    }

    public Detail detail(Long actor, Long id) throws SQLException {
        var summary = requireParticipant(id, actor);
        var history = messages.findByConversationId(id).stream()
                .map(message -> new MessageView(message.getMessageId().toString(), message.getBody(),
                        actor.equals(message.getSenderId()), message.getSentAt())).toList();
        return new Detail(view(summary), history);
    }

    public void send(Long actor, Long id, String body) throws SQLException {
        ValidationUtil.requireText(body, "Tin nhắn", 2000);
        if (messages.insertForParticipant(id, actor, body.strip()) == 0) {
            requireParticipant(id, actor);
            throw new IllegalStateException("Cuộc trò chuyện hiện không nhận tin nhắn mới.");
        }
    }

    public void markRead(Long actor, Long id, Long throughMessageId) throws SQLException {
        requireParticipant(id, actor);
        messages.markReadThrough(id, actor, throughMessageId);
    }

    private ConversationSummary requireParticipant(Long id, Long actor) throws SQLException {
        return conversations.findForParticipant(id, actor).orElseThrow(ConversationNotFoundException::new);
    }

    private static ThreadView view(ConversationSummary summary) {
        var thread = summary.conversation();
        return new ThreadView(thread.getConversationId().toString(), summary.title(), summary.counterparty(),
                "OPEN".equals(thread.getStatus()), summary.unreadCount());
    }
}
