package com.studentmarketplace.services;

import static com.studentmarketplace.repositories.AdminRepositorySql.*;
import static com.studentmarketplace.utilities.JdbcUtil.inTransaction;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import org.springframework.stereotype.Service;
import com.studentmarketplace.repositories.ProductRepository;
import com.studentmarketplace.utilities.ValidationUtil;

@Service
public class ModerationWorkService {
    public record Action(String action, String note, Long assignee, Integer days) {}
    private final ProductRepository products = new ProductRepository();

    private static void changed(int count) {
        if (count != 1) throw new IllegalStateException("Dữ liệu đã thay đổi hoặc bạn không phụ trách vụ việc này.");
    }

    public void handle(long actor, boolean admin, String kind, long id, Action input) throws SQLException {
        String action = input.action();
        ValidationUtil.requireText(action,"Thao tác",40);
        if (!"CLAIM".equals(action)) ValidationUtil.requireText(input.note(),"Lý do hoặc kết quả",500);
        String note = "CLAIM".equals(action) ? "Tiếp nhận" : input.note().strip();
        inTransaction(c -> {
            if ("ASSIGN".equals(action) || "CLAIM".equals(action)) {
                boolean claim = "CLAIM".equals(action);
                if (!claim && !admin) throw new SecurityException("Chỉ Admin được phân công.");
                Long owner = claim ? Long.valueOf(actor) : input.assignee();
                var staff = rows(c,"SELECT username FROM app_user WHERE user_id=? AND role IN ('ADMIN','MODERATOR') AND status='ACTIVE' FOR UPDATE",owner);
                if (staff.isEmpty()) throw new IllegalArgumentException("Nhân sự không hợp lệ.");
                if ("REPORT".equals(kind) && !rows(c, """
                        SELECT r.report_id FROM report r JOIN app_user u ON u.user_id=r.target_user_id
                        WHERE r.report_id=? AND u.role<>'STUDENT'
                        """,id).isEmpty() && rows(c,"SELECT user_id FROM app_user WHERE user_id=? AND role='ADMIN'",owner).isEmpty())
                    throw new SecurityException("Chỉ Admin được xử lý báo cáo về nhân sự.");
                int count = switch (kind) {
                    case "REPORT" -> update(c, """
                            UPDATE report SET handled_by=?,assigned_at=NOW(),status='IN_PROGRESS'
                            WHERE report_id=? AND status IN ('PENDING','IN_PROGRESS','ESCALATED')
                            AND (? OR (status='PENDING' AND handled_by IS NULL))
                            """,owner,id,!claim);
                    case "DISPUTE" -> update(c, """
                            UPDATE order_dispute SET investigator_id=?,assigned_at=NOW(),recommendation=NULL
                            WHERE dispute_id=? AND decision IS NULL AND (? OR investigator_id IS NULL)
                            """,owner,id,!claim);
                    case "SUPPORT" -> update(c, """
                            UPDATE support_ticket SET assigned_admin_id=?,assigned_at=NOW(),status='IN_PROGRESS'
                            WHERE ticket_id=? AND status IN ('OPEN','IN_PROGRESS') AND (? OR assigned_admin_id IS NULL)
                            """,owner,id,!claim);
                    default -> throw new IllegalArgumentException("Loại công việc không hợp lệ.");
                };
                changed(count);
                audit(c,actor,kind+"_"+action,id,staff.getFirst().get("username")+" · "+note);
            } else if ("REPORT".equals(kind)) {
                ValidationUtil.oneOf(action,"Kết quả","DISMISSED","RESOLVED","ESCALATED");
                changed(update(c, """
                        UPDATE report SET status=?,resolution_note=?,handled_at=CASE WHEN ?='ESCALATED' THEN NULL ELSE NOW() END
                        WHERE report_id=? AND status='IN_PROGRESS' AND handled_by=?
                        """,action,note,action,id,actor));
                audit(c,actor,"REPORT_"+action,id,note);
            } else if ("DISPUTE".equals(kind)) {
                ValidationUtil.oneOf(action,"Thao tác","REQUEST","ESCALATED");
                if ("REQUEST".equals(action)) {
                    changed(update(c, """
                            UPDATE order_dispute SET evidence_request=?,awaiting_evidence=TRUE
                            WHERE dispute_id=? AND investigator_id=? AND decision IS NULL AND recommendation IS NULL
                            """,note,id,actor));
                    audit(c,actor,"DISPUTE_REQUEST",id,note);
                    update(c, """
                            INSERT INTO moderation_notice(user_id,audit_id,title,reason)
                            SELECT opened_by,currval(pg_get_serial_sequence('admin_audit','audit_id')),CONCAT('Bổ sung bằng chứng đơn #',order_id),?
                            FROM order_dispute WHERE dispute_id=?
                            """,note,id);
                } else {
                    changed(update(c, """
                            UPDATE order_dispute SET recommendation=? WHERE dispute_id=? AND investigator_id=?
                            AND decision IS NULL AND recommendation IS NULL AND awaiting_evidence=FALSE
                            """,note,id,actor));
                    audit(c,actor,"DISPUTE_ESCALATED",id,note);
                }
            } else if ("PENALTY".equals(kind) && "REVOKE".equals(action)) {
                if (!admin) throw new SecurityException("Chỉ Admin được thu hồi quyết định.");
                revoke(c,actor,id,note);
            } else {
                sanction(c,actor,kind,id,action,note,input.days());
            }
            return null;
        });
    }

    private void sanction(Connection c,long actor,String kind,long id,String action,String note,Integer days) throws SQLException {
        String select = switch (kind) {
            case "ACCOUNT" -> "SELECT user_id student FROM app_user WHERE user_id=? AND role='STUDENT' FOR UPDATE";
            case "PRODUCT" -> "SELECT seller_id student FROM product WHERE product_id=? AND status='ACTIVE' FOR UPDATE";
            case "REVIEW" -> "SELECT reviewer_id student FROM review WHERE review_id=? AND hidden=FALSE FOR UPDATE";
            default -> throw new IllegalArgumentException("Đối tượng không hợp lệ.");
        };
        var result = rows(c,select,id);
        if (result.isEmpty()) throw new SecurityException("Chỉ được xử lý nội dung hợp lệ của sinh viên.");
        long student = Long.parseLong(result.getFirst().get("student").toString());
        if (rows(c,"SELECT user_id FROM app_user WHERE user_id=? AND role='STUDENT' FOR UPDATE",student).isEmpty())
            throw new SecurityException("Không thể xử lý tài khoản nhân sự.");
        String title = switch (kind + ":" + action) {
            case "ACCOUNT:REMIND" -> "Nhắc nhở";
            case "ACCOUNT:WARN" -> "Cảnh cáo";
            case "ACCOUNT:LOCK" -> {
                if (days == null || !List.of(1,3,7).contains(days)) throw new IllegalArgumentException("Chỉ được khóa 1, 3 hoặc 7 ngày.");
                changed(update(c,"UPDATE app_user SET status='LOCKED',locked_until=NOW()+(? * INTERVAL '1 DAY') WHERE user_id=? AND status='ACTIVE'",days,id));
                yield "Tài khoản bị khóa " + days + " ngày";
            }
            case "PRODUCT:HIDE_PRODUCT" -> {
                changed(update(c,"UPDATE product SET status='HIDDEN',moderation_hold=TRUE WHERE product_id=?",id));
                yield "Tin đăng #" + id + " đã bị ẩn";
            }
            case "REVIEW:HIDE_REVIEW" -> {
                changed(update(c,"UPDATE review SET hidden=TRUE WHERE review_id=?",id));
                yield "Đánh giá #" + id + " đã bị ẩn";
            }
            default -> throw new IllegalArgumentException("Thao tác không hợp lệ.");
        };
        audit(c,actor,"MOD_"+action,id,note);
        update(c, """
                INSERT INTO moderation_penalty(audit_id,student_id,action_type,target_id,expires_at)
                SELECT currval(pg_get_serial_sequence('admin_audit','audit_id')),user_id,?,?,CASE WHEN ?='LOCK' THEN locked_until ELSE NULL END FROM app_user WHERE user_id=?
                """,action,id,action,student);
        update(c,"INSERT INTO moderation_notice(user_id,audit_id,title,reason) VALUES (?,currval(pg_get_serial_sequence('admin_audit','audit_id')),?,?)",student,title,note);
    }

    private void revoke(Connection c,long actor,long id,String note) throws SQLException {
        var penalties = rows(c,"SELECT * FROM moderation_penalty WHERE audit_id=? AND revoked_at IS NULL FOR UPDATE",id);
        if (penalties.isEmpty()) throw new IllegalStateException("Quyết định không còn hiệu lực.");
        var p = penalties.getFirst();
        long target = Long.parseLong(p.get("target_id").toString());
        String action = p.get("action_type").toString();
        if (rows(c,"SELECT audit_id FROM moderation_penalty WHERE action_type=? AND target_id=? AND audit_id>?",action,target,id).isEmpty()) {
            switch (action) {
                case "LOCK" -> update(c,"UPDATE app_user SET status='ACTIVE',locked_until=NULL WHERE user_id=? AND role='STUDENT' AND status='LOCKED' AND locked_until=CAST(? AS timestamp)",target,p.get("expires_at"));
                case "HIDE_PRODUCT" -> {
                    if (!rows(c,"SELECT product_id FROM product WHERE product_id=? AND moderation_hold=TRUE FOR UPDATE",target).isEmpty())
                        changed(products.moderate(c,target,"ACTIVE"));
                }
                case "HIDE_REVIEW" -> update(c,"UPDATE review SET hidden=FALSE WHERE review_id=?",target);
            }
        }
        update(c,"UPDATE moderation_penalty SET revoked_at=NOW(),revoked_by=?,revoke_reason=? WHERE audit_id=?",actor,note,id);
        audit(c,actor,"MOD_REVOKE",id,note);
        update(c,"INSERT INTO moderation_notice(user_id,audit_id,title,reason) VALUES (?,currval(pg_get_serial_sequence('admin_audit','audit_id')),?,?)",
                p.get("student_id"),"Đã thu hồi quyết định #"+id,note);
    }
}
