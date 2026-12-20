package com.studentmarketplace.controllers;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.studentmarketplace.repositories.AdminNotificationRepository;
import com.studentmarketplace.repositories.AdminReviewRepository;
import com.studentmarketplace.repositories.StatisticsRepository;
import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.services.ReportExport;
import com.studentmarketplace.services.TradeService;
import com.studentmarketplace.utilities.ValidationUtil;

@RestController
@RequestMapping("/api/admin")
public class AdminReviewController {
    private final AuthService auth;
    private final TradeService trades;
    private final ReportExport export;
    private final StatisticsRepository stats = new StatisticsRepository();
    private final AdminNotificationRepository notifications = new AdminNotificationRepository();
    private final AdminReviewRepository reviews = new AdminReviewRepository();

    public AdminReviewController(AuthService auth, TradeService trades, ReportExport export) {
        this.auth = auth;
        this.trades = trades;
        this.export = export;
    }

    @GetMapping("/notifications")
    public ResponseEntity<AdminNotificationRepository.Inbox> notifications(HttpServletRequest request) throws SQLException {
        long admin = auth.requireAdmin(request, "xem thông báo quản trị");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(notifications.list(admin,false));
    }

    @PutMapping("/notifications/{kind}/{id}/read")
    public ResponseEntity<Void> read(HttpServletRequest request, @PathVariable String kind,
                                     @PathVariable String id) throws SQLException {
        long admin = auth.requireAdmin(request, "đánh dấu thông báo quản trị");
        notifications.markRead(admin, false, kind, ValidationUtil.parseId(id));
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/notifications/read")
    public ResponseEntity<Void> readAll(HttpServletRequest request) throws SQLException {
        notifications.markRead(auth.requireAdmin(request, "đánh dấu thông báo quản trị"), false, null, null);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/statistics")
    public ResponseEntity<?> statistics(HttpServletRequest request, @RequestParam LocalDate from, @RequestParam LocalDate to,
            @RequestParam(defaultValue="day") String interval, @RequestParam(defaultValue="json") String format)
            throws SQLException, IOException {
        auth.requireAdmin(request,"xem thống kê");
        ValidationUtil.oneOf(format,"Định dạng","json","xlsx","pdf");
        var result = stats.report(from,to,interval);
        var response = ResponseEntity.ok().cacheControl(CacheControl.noStore());
        if ("json".equals(format)) return response.body(result);
        boolean pdf = "pdf".equals(format);
        return response.header("Content-Type",pdf ? "application/pdf" : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                .header("Content-Disposition","attachment; filename=vku-" + from + "-" + to + "." + format)
                .body(pdf ? export.pdf(result) : export.excel(result));
    }

    @GetMapping("/{section:orders|disputes|audit}")
    public AdminReviewRepository.Page list(HttpServletRequest request, @PathVariable String section,
            @RequestParam(defaultValue="") String q, @RequestParam(defaultValue="") String status,
            @RequestParam(defaultValue="1") int page) throws SQLException {
        auth.requireAdmin(request,"xem dữ liệu quản trị");
        return reviews.page(section,q.strip(),status,page);
    }

    @GetMapping("/orders/{id}")
    public AdminReviewRepository.OrderDetail order(HttpServletRequest request, @PathVariable String id) throws SQLException {
        auth.requireAdmin(request,"xem giao dịch");
        return reviews.order(ValidationUtil.parseId(id));
    }

    @GetMapping("/accounts/{id}")
    public AdminReviewRepository.AccountDetail account(HttpServletRequest request, @PathVariable String id) throws SQLException {
        auth.requireAdmin(request,"xem hồ sơ");
        return reviews.account(ValidationUtil.parseId(id));
    }

    @PostMapping("/orders/{id}/decision")
    public ResponseEntity<Void> decide(HttpServletRequest request, @PathVariable String id,
            @RequestBody TradeService.Decision decision) throws SQLException {
        trades.resolve(auth.requireAdmin(request,"phân xử tranh chấp"), ValidationUtil.parseId(id), decision);
        return ResponseEntity.noContent().build();
    }
}
