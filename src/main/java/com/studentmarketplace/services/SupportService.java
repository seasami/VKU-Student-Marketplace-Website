package com.studentmarketplace.services;

import java.sql.SQLException;
import static com.studentmarketplace.repositories.AdminRepositorySql.audit;
import static com.studentmarketplace.utilities.JdbcUtil.inTransaction;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.studentmarketplace.models.SupportTicket;
import com.studentmarketplace.models.SupportTicketMessage;
import com.studentmarketplace.repositories.SupportTicketMessageRepository;
import com.studentmarketplace.repositories.SupportTicketRepository;
import com.studentmarketplace.utilities.ValidationUtil;

@Service
public class SupportService {
    private static final Set<String> OPEN = Set.of("OPEN", "IN_PROGRESS");
    private final SupportTicketRepository tickets = new SupportTicketRepository();
    private final SupportTicketMessageRepository messages = new SupportTicketMessageRepository();

    public record Input(String subject, String description, String priority) {}
    public record TicketView(String id, String subject, String priority, String status, LocalDateTime createdAt) {}
    public record Reply(String body, boolean mine, LocalDateTime sentAt) {}
    public record Detail(TicketView ticket, String description, String resolutionNote, List<Reply> replies,
                         boolean canReply, boolean canClaim, boolean canResolve, boolean canClose) {}

    public Long create(Long requester, Input input) throws SQLException {
        ValidationUtil.requireText(input.subject(), "Tiêu đề", 180);
        ValidationUtil.requireText(input.description(), "Mô tả", 5000);
        String priority = input.priority() == null ? "NORMAL" : input.priority();
        ValidationUtil.oneOf(priority, "Mức ưu tiên", "LOW", "NORMAL", "HIGH", "URGENT");
        var ticket = new SupportTicket(requester, input.subject().strip(), input.description().strip());
        ticket.setPriority(priority);
        return tickets.insert(ticket);
    }

    public List<TicketView> list(Long actor, boolean admin, String status) throws SQLException {
        if (status != null) ValidationUtil.oneOf(status, "Trạng thái", "OPEN", "IN_PROGRESS", "RESOLVED", "CLOSED");
        var rows = admin ? tickets.findByStatus(status) : tickets.findByRequesterId(actor);
        return rows.stream().filter(ticket -> status == null || status.equals(ticket.getStatus()))
                .map(SupportService::view).toList();
    }

    public Detail detail(Long actor, boolean admin, Long id) throws SQLException {
        var ticket = requireVisible(actor, admin, id);
        boolean assigned = admin && actor.equals(ticket.getAssignedAdminId());
        boolean open = OPEN.contains(ticket.getStatus());
        var replies = messages.findByTicketId(id).stream()
                .map(reply -> new Reply(reply.getBody(), actor.equals(reply.getSenderId()), reply.getSentAt())).toList();
        return new Detail(view(ticket), ticket.getDescription(), ticket.getResolutionNote(), replies,
                open && (assigned || actor.equals(ticket.getRequesterId())),
                admin && open && ticket.getAssignedAdminId() == null,
                assigned && "IN_PROGRESS".equals(ticket.getStatus()), assigned && "RESOLVED".equals(ticket.getStatus()));
    }

    public void reply(Long actor, boolean admin, Long id, String body) throws SQLException {
        ValidationUtil.requireText(body, "Nội dung phản hồi", 5000);
        var ticket = requireVisible(actor, admin, id);
        if (!actor.equals(ticket.getRequesterId()) && !actor.equals(ticket.getAssignedAdminId())) {
            throw new SecurityException("Chỉ người tạo hoặc quản trị viên phụ trách mới được phản hồi.");
        }
        if (!OPEN.contains(ticket.getStatus())) throw new IllegalStateException("Phiếu đã kết thúc.");
        try {
            messages.insert(new SupportTicketMessage(id, actor, body.strip()));
        } catch (SQLException exception) {
            if ("45000".equals(exception.getSQLState())) {
                throw new IllegalStateException("Phiếu vừa đổi trạng thái hoặc người phụ trách.", exception);
            }
            throw exception;
        }
    }

    public void act(Long admin, Long id, String action, String note) throws SQLException {
        requireVisible(admin, true, id);
        ValidationUtil.oneOf(action, "Thao tác", "CLAIM", "RESOLVE", "CLOSE");
        inTransaction(c -> {
            int updated = switch (action) {
                case "CLAIM" -> tickets.assignAdmin(c,id, admin);
                case "RESOLVE" -> {
                    ValidationUtil.requireText(note, "Kết quả xử lý", 1000);
                    yield tickets.resolve(c,id, admin, note.strip());
                }
                case "CLOSE" -> tickets.close(c,id, admin);
                default -> throw new IllegalArgumentException("Thao tác không hợp lệ.");
            };
            if (updated == 0) throw new IllegalStateException("Không thể thực hiện thao tác với trạng thái hoặc người phụ trách hiện tại.");
            audit(c,admin,"SUPPORT_" + action,id,note == null ? action : note);
            return null;
        });
    }

    private SupportTicket requireVisible(Long actor, boolean admin, Long id) throws SQLException {
        return tickets.findById(id).filter(ticket -> admin || actor.equals(ticket.getRequesterId()))
                .orElseThrow(() -> new AdministrationService.ItemNotFoundException("Không tìm thấy phiếu hỗ trợ."));
    }

    private static TicketView view(SupportTicket ticket) {
        return new TicketView(ticket.getTicketId().toString(), ticket.getSubject(), ticket.getPriority(),
                ticket.getStatus(), ticket.getCreatedAt());
    }
}
