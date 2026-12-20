package com.studentmarketplace.services;

import java.sql.SQLException;
import static com.studentmarketplace.repositories.AdminRepositorySql.audit;
import static com.studentmarketplace.utilities.JdbcUtil.inTransaction;
import java.time.LocalDateTime;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;

import com.studentmarketplace.models.Report;
import com.studentmarketplace.repositories.MessageRepository;
import com.studentmarketplace.repositories.ProductRepository;
import com.studentmarketplace.repositories.ReportRepository;
import com.studentmarketplace.repositories.ReviewRepository;
import com.studentmarketplace.repositories.UserRepository;
import com.studentmarketplace.utilities.ValidationUtil;

@Service
public class ReportService {
    private final ReportRepository reports = new ReportRepository();
    private final ProductRepository products = new ProductRepository();
    private final UserRepository users = new UserRepository();
    private final MessageRepository messages = new MessageRepository();
    private final ReviewRepository reviews = new ReviewRepository();
    private final AuthService auth;

    public ReportService(AuthService auth) {
        this.auth = auth;
    }

    public record Submission(String type, String productId, String username, String messageId, String reviewId,
                             String reason, String details) {}
    public record ReportView(String id, String type, String targetId, String target, String reporter, String reason,
                             String details, String status, String handler, LocalDateTime handledAt,
                             String resolutionNote, LocalDateTime createdAt) {}

    public Long submit(HttpServletRequest request, Submission input) throws SQLException {
        Long reporter = auth.requireProfileCompleted(request);
        ValidationUtil.oneOf(input.type(), "Loại báo cáo", "PRODUCT", "USER", "MESSAGE", "REVIEW");
        String reason = input.reason() == null ? null : input.reason().strip();
        ValidationUtil.requireText(reason, "Lý do báo cáo", 120);
        String details = optionalDescription(input.details());
        Report report = switch (input.type()) {
        case "PRODUCT" -> {
            Long id = ValidationUtil.parseId(input.productId());
            var listing = products.findAvailableListing(id).orElseThrow(SellerListingService.ListingNotFoundException::new);
            if (reporter.equals(listing.product().getSellerId())) {
                throw new IllegalArgumentException("Bạn không thể báo cáo tin của chính mình.");
            }
            yield Report.forProduct(reporter, id, reason, details);
        }
        case "USER" -> {
            String username = input.username() == null ? null : input.username().strip();
            ValidationUtil.requireText(username, "Tên người dùng", 100);
            var account = users.findByUsername(username)
                    .orElseThrow(() -> new AdministrationService.ItemNotFoundException("Không tìm thấy tài khoản được báo cáo."));
            if (reporter.equals(account.getUserId())) {
                throw new IllegalArgumentException("Bạn không thể báo cáo chính tài khoản mình.");
            }
            yield Report.forUser(reporter, account.getUserId(), reason, details);
        }
        case "MESSAGE" -> {
            Long id = ValidationUtil.parseId(input.messageId());
            var message = messages.findById(id)
                    .filter(item -> reporter.equals(item.getBuyerId()) || reporter.equals(item.getSellerId()))
                    .orElseThrow(() -> new AdministrationService.ItemNotFoundException("Không tìm thấy tin nhắn."));
            if (reporter.equals(message.getSenderId())) {
                throw new IllegalArgumentException("Bạn không thể báo cáo tin nhắn của mình.");
            }
            yield Report.forMessage(reporter, id, reason, details);
        }
        case "REVIEW" -> {
            Long id = ValidationUtil.parseId(input.reviewId());
            reviews.findById(id).filter(item -> reporter.equals(item.getRevieweeId()))
                    .orElseThrow(() -> new AdministrationService.ItemNotFoundException("Không tìm thấy đánh giá đã nhận."));
            yield Report.forReview(reporter, id, reason, details);
        }
        default -> throw new IllegalArgumentException("Loại báo cáo không hợp lệ.");
        };
        return reports.insert(report);
    }

    public List<ReportView> list(HttpServletRequest request, String status) throws SQLException {
        auth.requireAdmin(request, "xem báo cáo");
        if (status != null) {
            ValidationUtil.oneOf(status, "Trạng thái báo cáo", "PENDING", "IN_PROGRESS", "ESCALATED", "RESOLVED", "DISMISSED");
        }
        return reports.listForModeration(status).stream().map(row -> {
            Report report = row.report();
            Long target = switch (report.getTargetType()) {
                case "PRODUCT" -> report.getTargetProductId();
                case "USER" -> report.getTargetUserId();
                case "MESSAGE" -> report.getTargetMessageId();
                default -> report.getTargetReviewId();
            };
            return new ReportView(report.getReportId().toString(), report.getTargetType(), target.toString(),
                    row.target(), row.reporter(), report.getReason(), report.getDetails(), report.getStatus(),
                    row.handler(), report.getHandledAt(), report.getResolutionNote(), report.getCreatedAt());
        }).toList();
    }

    public void handle(HttpServletRequest request, Long id, String status, String resolutionNote) throws SQLException {
        Long admin = auth.requireAdmin(request, "xử lý báo cáo");
        ValidationUtil.oneOf(status, "Trạng thái xử lý", "IN_PROGRESS", "RESOLVED", "DISMISSED");
        if (reports.findById(id).isEmpty()) {
            throw new AdministrationService.ItemNotFoundException("Không tìm thấy báo cáo.");
        }
        inTransaction(c -> {
            int changed;
            if ("IN_PROGRESS".equals(status)) {
                changed = reports.start(c,id, admin);
            } else {
                String note = resolutionNote == null ? null : resolutionNote.strip();
                ValidationUtil.requireText(note, "Kết quả xử lý", 500);
                changed = reports.handle(c,id, admin, status, note);
            }
            if (changed == 0) {
                throw new IllegalStateException("Báo cáo đã đổi trạng thái. Hãy tải lại trang để xem kết quả mới nhất.");
            }
            audit(c,admin,"REPORT_" + status,id,resolutionNote == null ? status : resolutionNote);
            return null;
        });
    }

    private static String optionalDescription(String details) {
        if (details == null || details.isBlank()) return null;
        String text = details.strip();
        ValidationUtil.requireText(text, "Mô tả báo cáo", 5000);
        return text;
    }
}
