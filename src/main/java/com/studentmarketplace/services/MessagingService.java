package com.studentmarketplace.services;

import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.web.multipart.MultipartFile;
import com.studentmarketplace.repositories.AvatarRepository;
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

    public record ThreadView(String id, String title, String counterparty, boolean canMessage, long unreadCount,
                             boolean avatar, String preview, LocalDateTime latest) {}
    public record MessageView(String id, String body, boolean hasImage, boolean mine, LocalDateTime sentAt) {}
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
                .map(message -> new MessageView(message.getMessageId().toString(), message.getBody(), message.hasImage(),
                        actor.equals(message.getSenderId()), message.getSentAt())).toList();
        return new Detail(view(summary), history);
    }

    public void send(Long actor, Long id, String body) throws SQLException {
        ValidationUtil.requireText(body, "Tin nhắn", 2000);
        insert(actor,id,body.strip(),null);
    }

    public byte[] image(Long actor, Long messageId) throws SQLException {
        return messages.imageForParticipant(messageId,actor).orElseThrow(ConversationNotFoundException::new);
    }

    public byte[] avatar(Long actor, Long id) throws SQLException {
        var thread = requireParticipant(id,actor).conversation();
        Long other = actor.equals(thread.getBuyerId()) ? thread.getSellerId() : thread.getBuyerId();
        return new AvatarRepository().find(other).orElseThrow(ConversationNotFoundException::new);
    }

    public void sendImage(Long actor, Long id, String caption, MultipartFile file) throws SQLException {
        requireParticipant(id,actor);
        if (!caption.isBlank()) ValidationUtil.requireText(caption,"Tin nhắn",2000);
        if (file.isEmpty() || file.getSize() > 5 * 1024 * 1024)
            throw new IllegalArgumentException("Chọn ảnh JPEG hoặc PNG tối đa 5 MB.");
        insert(actor,id,caption.strip(),encodeImage(file));
    }

    private static byte[] encodeImage(MultipartFile file) {
        try (var stream = file.getInputStream(); var input = new MemoryCacheImageInputStream(stream)) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IllegalArgumentException("Tệp không phải là ảnh.");
            var reader = readers.next();
            try {
                String format = reader.getFormatName();
                if (!"JPEG".equalsIgnoreCase(format) && !"PNG".equalsIgnoreCase(format))
                    throw new IllegalArgumentException("Chỉ hỗ trợ ảnh JPEG hoặc PNG.");
                reader.setInput(input);
                int width = reader.getWidth(0), height = reader.getHeight(0);
                if (width > 8192 || height > 8192 || (long) width * height > 25_000_000)
                    throw new IllegalArgumentException("Độ phân giải ảnh quá lớn.");
                var params = reader.getDefaultReadParam();
                int sample = Math.max(1,Math.max(width,height)/2048);
                params.setSourceSubsampling(sample,sample,0,0);
                var source = reader.read(0,params);
                double scale = Math.min(1,2048.0 / Math.max(source.getWidth(), source.getHeight()));
                var image = new BufferedImage(Math.max(1,(int)(source.getWidth()*scale)),
                        Math.max(1,(int)(source.getHeight()*scale)),BufferedImage.TYPE_INT_RGB);
                var graphics = image.createGraphics();
                try {
                    graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    graphics.drawImage(source,0,0,image.getWidth(),image.getHeight(),Color.WHITE,null);
                } finally {
                    graphics.dispose();
                }
                var bytes = new ByteArrayOutputStream();
                if (!ImageIO.write(image,"jpeg",bytes)) throw new IllegalStateException("Không thể lưu ảnh.");
                return bytes.toByteArray();
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Không thể đọc ảnh đã chọn.",e);
        }
    }

    private void insert(Long actor, Long id, String body, byte[] image) throws SQLException {
        if (messages.insertForParticipant(id, actor, body, image) == 0) {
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
                "OPEN".equals(thread.getStatus()), summary.unreadCount(),summary.avatar(),summary.preview(),summary.latest());
    }
}
