package com.studentmarketplace.repositories;

import static com.studentmarketplace.repositories.AdminRepositorySql.rows;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import com.studentmarketplace.utilities.JdbcUtil;

public class AdminReviewRepository {
    public record Page(List<Map<String,Object>> items, boolean more) {}
    public record OrderDetail(Map<String,Object> order, List<Map<String,Object>> history,
                              List<Map<String,Object>> disputes) {}
    public record AccountDetail(Map<String,Object> account, List<Map<String,Object>> orders,
                                List<Map<String,Object>> violations, List<Map<String,Object>> reports) {}

    private static final String ORDERS = """
            SELECT CAST(o.order_id AS TEXT) AS id, p.title AS product, b.username AS buyer, s.username AS seller,
                   o.status, o.payment_method AS method, o.quantity, o.item_amount AS amount, o.created_at AS created
            """;
    private static final String PARTIES = """
             FROM market_order o JOIN product p ON o.product_id=p.product_id
             JOIN app_user b ON b.user_id=o.buyer_id JOIN app_user s ON s.user_id=o.seller_id
            """;

    public Page page(String section, String query, String status, int page) throws SQLException {
        if (page < 1 || query.length() > 160) throw new IllegalArgumentException("Bộ lọc không hợp lệ.");
        long offset = (page - 1L) * 20;
        return JdbcUtil.inTransaction(c -> {
            var found = switch (section) {
                case "orders", "disputes" -> rows(c, ORDERS + PARTIES + """
                        WHERE (?='' OR o.status=?) AND (?='' OR CAST(o.order_id AS TEXT)=?
                        OR strpos(lower(CONCAT_WS(' ',p.title,b.username,s.username)),lower(?))>0)
                        """ + (section.equals("disputes") ? " AND EXISTS (SELECT 1 FROM order_dispute x WHERE x.order_id=o.order_id)" : "")
                        + " ORDER BY o.order_id DESC LIMIT 21 OFFSET ?", status,status,query,query,query,offset);
                case "audit" -> rows(c, """
                        SELECT created_at AS created, actor_name AS actor, actor_id AS "actorId",
                               action_name AS action, target_id AS target, detail
                        FROM admin_audit WHERE strpos(lower(CONCAT_WS(' ',actor_name,action_name,target_id,detail)),lower(?))>0
                        ORDER BY audit_id DESC LIMIT 21 OFFSET ?
                        """, query,offset);
                default -> throw new IllegalArgumentException("Mục quản trị không hợp lệ.");
            };
            return new Page(found.subList(0, Math.min(found.size(),20)), found.size()>20);
        });
    }

    public OrderDetail order(Long id) throws SQLException {
        return JdbcUtil.inTransaction(c -> {
            var found = rows(c, ORDERS + """
                    ,o.unit_price AS price, o.accepted_at AS accepted, o.paid_at AS paid, o.completed_at AS completed,o.completed_by_admin AS "completedBy",
                    o.buyer_confirmed_at AS "buyerConfirmed", o.seller_confirmed_at AS "sellerConfirmed",
                    o.cancel_reason AS cancellation, d.status AS payment, CASE WHEN d.status='REFUNDED' THEN 0 ELSE d.fee_amount END AS fee, CASE WHEN d.status='REFUNDED' THEN 0 ELSE d.seller_net_amount END AS net
                    """ + PARTIES + " LEFT JOIN payment_detail d ON d.order_id=o.order_id WHERE o.order_id=?",id);
            if (found.isEmpty()) throw new IllegalArgumentException("Không tìm thấy đơn hàng.");
            return new OrderDetail(found.getFirst(), rows(c, """
                    SELECT h.created_at AS created,u.username AS actor,h.new_status AS status,h.note
                    FROM order_status_history h LEFT JOIN app_user u ON u.user_id=h.changed_by
                    WHERE h.order_id=? ORDER BY history_id DESC
                    """,id), rows(c, """
                    SELECT CAST(x.dispute_id AS TEXT) AS \"disputeId\",x.opened_at AS created,u.username AS actor,
                           x.reason,x.evidence,x.evidence_request AS \"evidenceRequest\",x.recommendation,x.decision,x.resolution,x.decided_at AS decided,a.username AS \"adminName\",
                           CASE WHEN x.returned THEN 'Đã nhận lại hàng' ELSE 'Không hoàn kho' END AS stock
                    FROM order_dispute x JOIN app_user u ON u.user_id=x.opened_by LEFT JOIN app_user a ON a.user_id=x.decided_by
                    WHERE x.order_id=? ORDER BY x.dispute_id DESC
                    """,id));
        });
    }

    public AccountDetail account(Long id) throws SQLException {
        return JdbcUtil.inTransaction(c -> {
            var found = rows(c, """
                    SELECT u.username,u.email,u.role,u.status,u.locked_until AS \"untilDate\",u.created_at AS created,
                           COALESCE(s.fullname,a.fullname,m.fullname) AS \"fullName\",COALESCE(s.phone,a.phone,m.phone) AS phone,
                           COALESCE(s.dob,a.dob,m.dob) AS dob,COALESCE(s.gender,a.gender,m.gender) AS gender,
                           s.student_code AS \"studentCode\",s.faculty,s.major,s.bio,a.admin_code AS \"adminCode\",
                           m.moderator_code AS \"moderatorCode\",COALESCE(a.department,m.department) AS department
                    FROM app_user u LEFT JOIN student s USING(user_id) LEFT JOIN admin a USING(user_id)
                    LEFT JOIN moderator m USING(user_id) WHERE u.user_id=?
                    """,id);
            if (found.isEmpty()) throw new IllegalArgumentException("Không tìm thấy tài khoản.");
            return new AccountDetail(found.getFirst(), rows(c, ORDERS + PARTIES +
                    " WHERE ? IN (o.buyer_id,o.seller_id) ORDER BY o.order_id DESC",id), rows(c, """
                    SELECT n.created_at AS created,n.title,n.reason,a.actor_name AS actor FROM moderation_notice n
                    JOIN admin_audit a USING(audit_id) WHERE n.user_id=? ORDER BY n.notice_id DESC
                    """,id), rows(c, """
                    SELECT r.created_at AS created,r.target_type AS target,r.status,r.reason,r.resolution_note AS resolution
                    FROM report r LEFT JOIN product p ON p.product_id=r.target_product_id
                    LEFT JOIN message m ON m.message_id=r.target_message_id LEFT JOIN review v ON v.review_id=r.target_review_id
                    WHERE ? IN (r.target_user_id,p.seller_id,m.sender_id,v.reviewer_id) ORDER BY report_id DESC
                    """,id));
        });
    }
}
