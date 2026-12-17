package com.studentmarketplace.services;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;

import com.studentmarketplace.models.Report;
import com.studentmarketplace.repositories.ProductRepository;
import com.studentmarketplace.repositories.ReportRepository;
import com.studentmarketplace.repositories.UserRepository;
import com.studentmarketplace.utilities.ValidationUtil;

@Service
public class ReportService {
    private final ReportRepository reports = new ReportRepository();
    private final ProductRepository products = new ProductRepository();
    private final UserRepository users = new UserRepository();
    private final AuthService auth;

    public ReportService(AuthService auth) {
        this.auth = auth;
    }

    public record Submission(String type, String productId, String username, String reason, String details) {}
    public record ReportView(String id, String type, String targetId, String target, String reporter, String reason,
                             String details, String status, String handler, LocalDateTime handledAt,
                             String resolutionNote, LocalDateTime createdAt) {}

    public Long submit(HttpServletRequest request, Submission input) throws SQLException {
        Long reporter = auth.requireProfileCompleted(request);
        ValidationUtil.oneOf(input.type(), "Loại báo cáo", "PRODUCT", "USER");
        String reason = input.reason() == null ? null : input.reason().strip();
        ValidationUtil.requireText(reason, "Lý do báo cáo", 120);
        String details = optionalDescription(input.details());
        Report report;
        if ("PRODUCT".equals(input.type())) {
            Long id = ValidationUtil.parseId(input.productId());
            var listing = products.findAvailableListing(id).orElseThrow(SellerListingService.ListingNotFoundException::new);
            if (reporter.equals(listing.product().getSellerId())) {
                throw new IllegalArgumentException("Bạn không thể báo cáo tin của chính mình.");
            }
            report = Report.forProduct(reporter, id, reason, details);
        } else {
            String username = input.username() == null ? null : input.username().strip();
            ValidationUtil.requireText(username, "Tên người dùng", 100);
            var account = users.findByUsername(username)
                    .orElseThrow(() -> new AdministrationService.ItemNotFoundException("Không tìm thấy tài khoản được báo cáo."));
            if (reporter.equals(account.getUserId())) {
                throw new IllegalArgumentException("Bạn không thể báo cáo chính tài khoản mình.");
            }
            report = Report.forUser(reporter, account.getUserId(), reason, details);
        }
        return reports.insert(report);
    }

    public List<ReportView> list(HttpServletRequest request, String status) throws SQLException {
        auth.requireAdmin(request, "xem báo cáo");
        if (status != null) {
            ValidationUtil.oneOf(status, "Trạng thái báo cáo", "PENDING", "IN_PROGRESS", "RESOLVED", "DISMISSED");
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
        int changed;
        if ("IN_PROGRESS".equals(status)) {
            changed = reports.start(id, admin);
        } else {
            String note = resolutionNote == null ? null : resolutionNote.strip();
            ValidationUtil.requireText(note, "Kết quả xử lý", 500);
            changed = reports.handle(id, admin, status, note);
        }
        if (changed == 0) {
            throw new IllegalStateException("Báo cáo đã đổi trạng thái. Hãy tải lại trang để xem kết quả mới nhất.");
        }
    }

    private static String optionalDescription(String details) {
        if (details == null || details.isBlank()) return null;
        String text = details.strip();
        ValidationUtil.requireText(text, "Mô tả báo cáo", 5000);
        return text;
    }
}
