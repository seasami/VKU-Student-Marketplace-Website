package com.studentmarketplace.repositories;

import static com.studentmarketplace.repositories.AdminRepositorySql.rows;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import com.studentmarketplace.utilities.JdbcUtil;

public class ModerationWorkRepository {
    // Each case has exactly one owner in its source table.
    private static final String CASES = """
        SELECT CASE WHEN u.role IN ('ADMIN','MODERATOR') THEN 'STAFF_REPORT' ELSE 'REPORT' END AS kind, r.report_id AS id, r.created_at AS created, r.handled_by AS owner,
               r.status, r.assigned_at AS assigned, r.handled_at AS finished, r.reason AS title,
               CONCAT_WS(' · ',r.target_type,CONCAT('#',COALESCE(r.target_user_id,r.target_review_id,
                   r.target_product_id,r.target_message_id)),COALESCE(p.title,u.username,v.comment,m.body),r.details,
                   r.resolution_note) AS detail,
               CASE WHEN r.reason ILIKE '%lừa đảo%' THEN 'URGENT' ELSE 'NORMAL' END AS priority
        FROM report r LEFT JOIN product p ON p.product_id=r.target_product_id
        LEFT JOIN app_user u ON u.user_id=r.target_user_id LEFT JOIN review v ON v.review_id=r.target_review_id
        LEFT JOIN message m ON m.message_id=r.target_message_id
        UNION ALL
        SELECT 'SUPPORT', ticket_id, created_at, assigned_admin_id, status, assigned_at, resolved_at,
               subject, description, priority FROM support_ticket
        UNION ALL
        SELECT 'DISPUTE', d.dispute_id,d.opened_at,d.investigator_id,
               CASE WHEN d.decision IS NOT NULL THEN 'RESOLVED' WHEN d.recommendation IS NOT NULL THEN 'ESCALATED'
                    WHEN d.investigator_id IS NULL THEN 'OPEN' ELSE 'IN_PROGRESS' END,
               d.assigned_at,d.decided_at,CONCAT('Đơn #',o.order_id,' · ',p.title),
               CONCAT_WS(' · ',d.reason,CONCAT('Số lượng ',o.quantity),CONCAT(o.item_amount,' đ'),d.evidence,
                   d.evidence_request,d.recommendation,d.resolution),'HIGH'
        FROM order_dispute d JOIN market_order o ON o.order_id=d.order_id JOIN product p ON p.product_id=o.product_id
        """;

    public List<Map<String,Object>> list(String section, long actor, boolean admin) throws SQLException {
        return JdbcUtil.inTransaction(c -> switch (section) {
            case "cases" -> rows(c, "SELECT w.*,u.username AS handler, w.owner=? AS mine, "
                    + "w.created < NOW()-INTERVAL '24 HOUR' AS overdue FROM (" + CASES
                    + ") w LEFT JOIN app_user u ON u.user_id=w.owner WHERE (w.owner=? OR ? OR "
                    + "w.status IN ('PENDING','OPEN','IN_PROGRESS','ESCALATED')) AND (w.kind<>'STAFF_REPORT' OR ?) ORDER BY w.created DESC", actor, actor, admin, admin);
            case "sent" -> rows(c, """
                    SELECT w.*,a.detail AS proposal,u.username handler,0 AS mine,0 AS overdue
                    FROM admin_audit a JOIN (
                    """ + CASES + """
                    ) w ON a.target_id=w.id AND a.action_name=CONCAT(w.kind,'_ESCALATED')
                    LEFT JOIN app_user u ON u.user_id=w.owner
                    WHERE a.actor_id=? ORDER BY a.audit_id DESC
                    """,actor);
            case "accounts" -> rows(c, """
                    SELECT user_id id,username,status,locked_until FROM app_user WHERE role='STUDENT' ORDER BY user_id DESC
                    """);
            case "products" -> rows(c, """
                    SELECT p.product_id id,u.username,p.title,p.description,p.status FROM product p
                    JOIN app_user u ON u.user_id=p.seller_id WHERE p.status IN ('ACTIVE','HIDDEN') ORDER BY id DESC
                    """);
            case "reviews" -> rows(c, """
                    SELECT r.review_id id,u.username,r.rating,r.comment,r.hidden FROM review r
                    JOIN app_user u ON u.user_id=r.reviewer_id ORDER BY id DESC
                    """);
            case "history" -> rows(c, """
                    SELECT p.audit_id id,p.action_type,p.target_id,p.student_id,u.username,a.actor_name,a.detail,
                           a.created_at,p.expires_at,p.revoked_at,p.revoke_reason
                    FROM moderation_penalty p JOIN admin_audit a USING(audit_id)
                    JOIN app_user u ON u.user_id=p.student_id ORDER BY p.audit_id DESC
                    """);
            case "audit" -> rows(c, """
                    SELECT a.audit_id id,a.actor_name,a.action_name,a.target_id,a.detail,a.created_at
                    FROM admin_audit a LEFT JOIN app_user u ON u.user_id=a.actor_id
                    WHERE a.actor_id=? OR (? AND u.role='MODERATOR') ORDER BY a.audit_id DESC
                    """,actor,admin);
            case "team" -> {
                if (!admin) throw new SecurityException("Chỉ quản trị viên được xem nhân sự.");
                yield rows(c, """
                        SELECT u.user_id id,u.username,u.status,u.locked_until,m.fullname,m.department,m.moderator_code
                        FROM app_user u JOIN moderator m USING(user_id) WHERE u.role='MODERATOR'
                        """);
            }
            case "performance" -> rows(c, """
                    SELECT u.user_id id,u.username,
                        COUNT(CASE WHEN w.status='IN_PROGRESS' THEN 1 END) working,
                        (SELECT COUNT(*) FROM admin_audit a WHERE a.actor_id=u.user_id
                            AND a.action_name IN ('REPORT_ESCALATED','DISPUTE_ESCALATED')) escalated,
                        COUNT(CASE WHEN w.finished IS NOT NULL THEN 1 END) completed,
                        COUNT(CASE WHEN DATE(w.finished)=CURRENT_DATE THEN 1 END) today,
                        ROUND(AVG(TRUNC(EXTRACT(EPOCH FROM (w.finished-w.assigned))/60))) minutes
                    FROM app_user u LEFT JOIN (
                    """ + CASES + """
                    ) w ON w.owner=u.user_id WHERE u.role='MODERATOR' AND (? OR u.user_id=?)
                    GROUP BY u.user_id,u.username
                    """, admin,actor);
            default -> throw new IllegalArgumentException("Mục kiểm duyệt không hợp lệ.");
        });
    }
}
