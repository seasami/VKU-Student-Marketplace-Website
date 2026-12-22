package com.studentmarketplace.controllers;

import static com.studentmarketplace.repositories.AdminRepositorySql.*;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import com.studentmarketplace.repositories.AdminNotificationRepository;
import com.studentmarketplace.repositories.ModerationWorkRepository;
import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.services.ModerationWorkService;
import com.studentmarketplace.utilities.JdbcUtil;
import com.studentmarketplace.utilities.ValidationUtil;

@Controller
public class ModeratorController {
    private final AuthService auth;
    private final ModerationWorkService work;
    private final ModerationWorkRepository repository = new ModerationWorkRepository();

    public ModeratorController(AuthService auth, ModerationWorkService work) {
        this.auth = auth;
        this.work = work;
    }

    private final AdminNotificationRepository notifications = new AdminNotificationRepository();

    private long moderator(HttpServletRequest request) throws SQLException {
        if (!auth.isModerator(request)) throw new SecurityException("Chỉ kiểm duyệt viên được xem thông báo này.");
        return auth.requireStaff(request);
    }

    @GetMapping("/api/moderator/notifications")
    @ResponseBody
    public AdminNotificationRepository.Inbox inbox(HttpServletRequest request) throws SQLException {
        return notifications.list(moderator(request),true);
    }

    @PutMapping({"/api/moderator/notifications/read","/api/moderator/notifications/{kind}/{id}/read"})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void read(HttpServletRequest request, @PathVariable(required=false) String kind,
                     @PathVariable(required=false) String id) throws SQLException {
        notifications.markRead(moderator(request),true,kind,id == null ? null : ValidationUtil.parseId(id));
    }

    @GetMapping("/moderator")
    public String dashboard(HttpServletRequest request) throws SQLException {
        if (!auth.isModerator(request)) return "redirect:/access-denied";
        return auth.hasCompletedProfile(request) ? "moderator/manage" : "redirect:/moderator/profile";
    }

    @GetMapping("/admin/team")
    public String team(HttpServletRequest request) throws SQLException {
        return auth.isAdmin(request) ? "admin/work" : "redirect:/access-denied";
    }

    @GetMapping("/api/moderation/{section}")
    @ResponseBody
    public List<Map<String,Object>> list(HttpServletRequest request, @PathVariable String section) throws SQLException {
        return repository.list(section,auth.requireStaff(request),auth.isAdmin(request));
    }

    @PostMapping("/api/moderation/{kind}/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void handle(HttpServletRequest request, @PathVariable String kind, @PathVariable String id,
                       @RequestBody ModerationWorkService.Action input) throws SQLException {
        work.handle(auth.requireStaff(request),auth.isAdmin(request),kind,ValidationUtil.parseId(id),input);
    }

    @GetMapping("/api/marketplace/orders/{id}/evidence")
    @ResponseBody
    public List<Map<String,Object>> evidence(HttpServletRequest request, @PathVariable String id) throws SQLException {
        long actor = auth.requireStudentProfile(request);
        return JdbcUtil.inTransaction(c -> rows(c, """
                SELECT evidence_request AS question FROM order_dispute
                WHERE order_id=? AND opened_by=? AND decision IS NULL AND awaiting_evidence=TRUE
                """,ValidationUtil.parseId(id),actor));
    }

    public record Evidence(String evidence) {}

    @PostMapping("/api/marketplace/orders/{id}/evidence")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void submit(HttpServletRequest request, @PathVariable String id, @RequestBody Evidence input) throws SQLException {
        long actor = auth.requireStudentProfile(request);
        long order = ValidationUtil.parseId(id);
        ValidationUtil.requireText(input.evidence(),"Bằng chứng",4000);
        JdbcUtil.inTransaction(c -> {
            var disputes = rows(c,"SELECT dispute_id FROM order_dispute WHERE order_id=? AND opened_by=? AND decision IS NULL AND awaiting_evidence=TRUE FOR UPDATE",order,actor);
            if (disputes.isEmpty()) throw new IllegalStateException("Không có yêu cầu bổ sung bằng chứng.");
            long dispute = Long.parseLong(disputes.getFirst().get("dispute_id").toString());
            update(c,"UPDATE order_dispute SET evidence=CONCAT(evidence,CHAR(10),'Bổ sung: ',?), awaiting_evidence=FALSE WHERE dispute_id=?",input.evidence().strip(),dispute);
            audit(c,actor,"DISPUTE_EVIDENCE",dispute,"Bổ sung bằng chứng đơn #"+order);
            return null;
        });
    }
}
