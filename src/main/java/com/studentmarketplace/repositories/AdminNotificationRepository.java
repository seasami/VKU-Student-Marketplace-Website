package com.studentmarketplace.repositories;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.studentmarketplace.utilities.JdbcUtil;

public class AdminNotificationRepository {
    public record Item(String kind, String id, String title, String detail, String path,
                       LocalDateTime createdAt, boolean unread) {}
    public record Inbox(List<Item> items, long unreadCount) {}

    // Pending work follows its source status. Audit events remain visible after processing.
    private static final String EVENTS = """
            SELECT 'DISPUTE' AS kind, dispute_id AS event_id, opened_at AS occurred,
                   CONCAT('Tranh chấp đơn hàng #', order_id) AS title, 'Cần phân xử' AS detail,
                   '/admin#disputes' AS path
            FROM order_dispute WHERE decision IS NULL
            UNION ALL
            SELECT 'REPORT', report_id, created_at, CONCAT('Báo cáo vi phạm #', report_id),
                   'Cần kiểm duyệt', '/admin#reports'
            FROM report WHERE status IN ('PENDING','IN_PROGRESS','ESCALATED')
            UNION ALL
            SELECT 'RISK', MAX(report_id), MAX(created_at), CONCAT('Cảnh báo tài khoản #', target_user_id),
                   CONCAT(COUNT(DISTINCT reporter_id), ' người báo cáo trong 24 giờ'), '/admin#reports'
            FROM report
            WHERE target_type='USER' AND status <> 'DISMISSED' AND created_at >= NOW() - INTERVAL '24 HOUR'
            GROUP BY target_user_id HAVING COUNT(DISTINCT reporter_id) >= 3
            UNION ALL
            SELECT 'WITHDRAWAL', withdrawal_id, requested_at, CONCAT('Yêu cầu rút tiền #', withdrawal_id),
                   'Chờ phê duyệt', '/marketplace/wallet'
            FROM withdrawal_request WHERE status='PENDING'
            UNION ALL
            SELECT 'SUPPORT', ticket_id, created_at, CONCAT('Phiếu hỗ trợ #', ticket_id),
                   subject, CONCAT('/marketplace/support?id=', ticket_id)
            FROM support_ticket WHERE status IN ('OPEN','IN_PROGRESS')
            UNION ALL
            SELECT 'ESCALATION',audit_id,created_at,'Kiểm duyệt viên chuyển vụ việc',detail,
                   CASE WHEN action_name='REPORT_ESCALATED' THEN '/admin#reports' ELSE '/admin#disputes' END
            FROM admin_audit WHERE action_name IN ('REPORT_ESCALATED','DISPUTE_ESCALATED')
            UNION ALL
            SELECT 'AUDIT', a.audit_id, a.created_at,
                   CASE a.action_name
                       WHEN 'FEE_CREATE' THEN 'Thêm quy tắc phí sàn'
                       WHEN 'FEE_DISABLE' THEN 'Ngừng áp dụng phí sàn'
                       WHEN 'ACCOUNT_CREATE' THEN 'Tạo tài khoản quản trị viên'
                       WHEN 'ACCOUNT_UNLOCK' THEN 'Mở khóa tài khoản quản trị viên'
                       ELSE 'Đổi trạng thái tài khoản quản trị viên'
                   END, CONCAT(a.actor_name, ' · ', a.detail), '/admin#audit'
            FROM admin_audit a LEFT JOIN app_user u ON u.user_id=a.target_id
            WHERE a.action_name IN ('FEE_CREATE','FEE_DISABLE')
               OR (u.role='ADMIN' AND a.action_name IN ('ACCOUNT_CREATE','ACCOUNT_STATUS','ACCOUNT_UNLOCK'))
            """;

    private static final String MODERATOR_EVENTS = """
            SELECT 'REPORT' AS kind,report_id AS event_id,created_at AS occurred,
                   CONCAT('Báo cáo #',report_id,' · ',reason) AS title,'Chờ tiếp nhận' AS detail,'/moderator#reports' AS path
            FROM report WHERE status='PENDING' AND NOT EXISTS (SELECT 1 FROM app_user WHERE user_id=target_user_id AND role<>'STUDENT')
            UNION ALL
            SELECT 'RISK',MAX(report_id),MAX(created_at),CONCAT('Cảnh báo tài khoản #',target_user_id),
                   CONCAT(COUNT(DISTINCT reporter_id),' người báo cáo trong 24 giờ'),'/moderator#reports'
            FROM report WHERE target_type='USER' AND EXISTS (SELECT 1 FROM app_user WHERE user_id=target_user_id AND role='STUDENT') AND status<>'DISMISSED' AND created_at>=NOW()-INTERVAL '24 HOUR'
            GROUP BY target_user_id HAVING COUNT(DISTINCT reporter_id)>=3
            UNION ALL
            SELECT 'SUPPORT',ticket_id,created_at,CONCAT('Phiếu hỗ trợ #',ticket_id),subject,CONCAT('/marketplace/support?id=',ticket_id)
            FROM support_ticket WHERE status='OPEN'
            UNION ALL
            SELECT 'DISPUTE',dispute_id,opened_at,CONCAT('Tranh chấp đơn #',order_id),reason,'/moderator#disputes'
            FROM order_dispute WHERE decision IS NULL AND investigator_id IS NULL
            UNION ALL
            SELECT 'WORK',a.audit_id,a.created_at,
                   CASE WHEN a.action_name='DISPUTE_EVIDENCE' THEN 'Đã bổ sung bằng chứng'
                        WHEN a.action_name ILIKE '%ASSIGN' THEN 'Bạn có việc được giao'
                        ELSE 'Admin đã phản hồi vụ việc' END,
                   a.detail,CASE WHEN a.action_name ILIKE '%ASSIGN' THEN '/moderator#mine' ELSE '/moderator#sent' END
            FROM admin_audit a
            LEFT JOIN report r ON r.report_id=a.target_id AND a.action_name='REPORT_ASSIGN'
            LEFT JOIN support_ticket s ON s.ticket_id=a.target_id AND a.action_name='SUPPORT_ASSIGN'
            LEFT JOIN order_dispute d ON d.dispute_id=a.target_id AND a.action_name IN ('DISPUTE_ASSIGN','DISPUTE_EVIDENCE')
            WHERE (a.action_name IN ('REPORT_ASSIGN','SUPPORT_ASSIGN','DISPUTE_ASSIGN','DISPUTE_EVIDENCE')
                   AND COALESCE(r.handled_by,s.assigned_admin_id,d.investigator_id)=(SELECT user_id FROM viewer))
               OR (a.action_name IN ('REPORT_RESOLVED','REPORT_DISMISSED','DISPUTE_COMPLETE','DISPUTE_DISMISS','DISPUTE_REFUND','DISPUTE_COD_RETURN')
                   AND EXISTS(SELECT 1 FROM admin_audit x LEFT JOIN order_dispute od ON od.dispute_id=x.target_id
                              WHERE x.actor_id=(SELECT user_id FROM viewer) AND x.audit_id<a.audit_id AND
                              ((x.action_name='REPORT_ESCALATED' AND a.action_name ILIKE 'REPORT_%' AND x.target_id=a.target_id)
                              OR (x.action_name='DISPUTE_ESCALATED' AND a.action_name ILIKE 'DISPUTE_%' AND od.order_id=a.target_id))))
            UNION ALL
            SELECT 'LATE_REPORT',report_id,created_at+INTERVAL '24 HOUR','Báo cáo quá 24 giờ',reason,'/moderator#reports'
            FROM report WHERE status IN ('PENDING','IN_PROGRESS') AND created_at<NOW()-INTERVAL '24 HOUR'
              AND NOT EXISTS (SELECT 1 FROM app_user WHERE user_id=target_user_id AND role<>'STUDENT')
              AND (handled_by IS NULL OR handled_by=(SELECT user_id FROM viewer))
            UNION ALL
            SELECT 'LATE_SUPPORT',ticket_id,created_at+INTERVAL '24 HOUR','Phiếu hỗ trợ quá 24 giờ',subject,'/marketplace/support'
            FROM support_ticket WHERE status IN ('OPEN','IN_PROGRESS') AND created_at<NOW()-INTERVAL '24 HOUR'
              AND (assigned_admin_id IS NULL OR assigned_admin_id=(SELECT user_id FROM viewer))
            UNION ALL
            SELECT 'LATE_DISPUTE',dispute_id,opened_at+INTERVAL '24 HOUR','Tranh chấp quá 24 giờ',reason,'/moderator#disputes'
            FROM order_dispute WHERE decision IS NULL AND recommendation IS NULL AND opened_at<NOW()-INTERVAL '24 HOUR'
              AND (investigator_id IS NULL OR investigator_id=(SELECT user_id FROM viewer))
            """;

    public Inbox list(long admin, boolean moderator) throws SQLException {
        String sql = """
                WITH viewer AS (SELECT ? AS user_id)
                SELECT e.*, r.admin_id IS NULL AS unread,
                       SUM((r.admin_id IS NULL)::int) OVER () AS unread_count
                FROM (
                """ + (moderator ? MODERATOR_EVENTS : EVENTS) + """
                ) e LEFT JOIN admin_notification_read r
                  ON r.admin_id=? AND r.event_kind=e.kind AND r.event_id=e.event_id
                ORDER BY unread DESC, occurred DESC, kind, event_id DESC LIMIT 50
                """;
        try (var connection = DatabaseConnection.getConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, admin);
            statement.setLong(2, admin);
            try (var rows = statement.executeQuery()) {
                List<Item> items = new ArrayList<>();
                long count = 0;
                while (rows.next()) {
                    count = rows.getLong("unread_count");
                    items.add(new Item(rows.getString("kind"), rows.getString("event_id"),
                            rows.getString("title"), rows.getString("detail"), rows.getString("path"),
                            rows.getObject("occurred", LocalDateTime.class), rows.getBoolean("unread")));
                }
                return new Inbox(items, count);
            }
        }
    }

    public void markRead(long admin, boolean moderator, String kind, Long id) throws SQLException {
        String sql = """
                INSERT INTO admin_notification_read(admin_id, event_kind, event_id)
                WITH viewer AS (SELECT ? AS user_id)
                SELECT ?, e.kind, e.event_id FROM (
                """ + (moderator ? MODERATOR_EVENTS : EVENTS) + """
                ) e WHERE (CAST(? AS text) IS NULL OR (e.kind=? AND e.event_id=?))
                ON CONFLICT DO NOTHING
                """;
        JdbcUtil.inTransaction(c -> AdminRepositorySql.update(c, sql, admin, admin, kind, kind, id));
    }
}
