package com.studentmarketplace.repositories;

import static com.studentmarketplace.repositories.AdminRepositorySql.rows;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.studentmarketplace.utilities.JdbcUtil;

public class StatisticsRepository {
    public record Report(LocalDate from, LocalDate to, Map<String,List<Map<String,Object>>> sections) {}

    public Report report(LocalDate from, LocalDate to, String interval) throws SQLException {
        if (to.isBefore(from) || to.isAfter(from.plusYears(10))) throw new IllegalArgumentException("Chọn khoảng thời gian hợp lệ, tối đa 10 năm.");
        String pattern = switch (interval) {
            case "day" -> "YYYY-MM-DD";
            case "month" -> "YYYY-MM";
            case "year" -> "YYYY";
            default -> throw new IllegalArgumentException("Kỳ thống kê không hợp lệ.");
        };
        LocalDate end = to.plusDays(1);
        return JdbcUtil.inTransaction(c -> {
            Map<String,List<Map<String,Object>>> data = new LinkedHashMap<>();
            data.put("Hiện tại", rows(c, """
                    SELECT (SELECT COUNT(*) FROM app_user) AS "Tài khoản",
                           (SELECT COUNT(*) FROM app_user WHERE role='STUDENT') AS "Sinh viên",
                           (SELECT COUNT(*) FROM app_user WHERE status='LOCKED') AS "Đang khóa",
                           (SELECT COUNT(*) FROM product) AS "Tin đăng",
                           (SELECT COUNT(*) FROM market_order) AS "Tổng đơn",
                           (SELECT COUNT(*) FROM report WHERE status IN ('PENDING','IN_PROGRESS','ESCALATED')) AS "Báo cáo chờ",
                           (SELECT COUNT(*) FROM support_ticket WHERE status IN ('OPEN','IN_PROGRESS')) AS "Phiếu hỗ trợ",
                           (SELECT COUNT(*) FROM market_order WHERE status='DISPUTED') AS "Tranh chấp",
                           (SELECT COUNT(*) FROM withdrawal_request WHERE status='PENDING') AS "Chờ rút tiền"
                    """));
            data.put("Trong kỳ", rows(c, """
                    SELECT (SELECT COUNT(*) FROM app_user WHERE role='STUDENT' AND created_at>=? AND created_at<?) AS "Sinh viên mới",
                           (SELECT COUNT(*) FROM product WHERE created_at>=? AND created_at<?) AS "Tin mới",
                           COUNT(*) AS "Đơn tạo mới", COALESCE(ROUND(100*AVG((status='COMPLETED')::int),2),0) AS "Thành công (%)",
                           COALESCE(SUM((status='CANCELLED')::int),0) AS "Đã hủy", COALESCE(SUM((status='EXPIRED')::int),0) AS "Hết hạn"
                    FROM market_order WHERE created_at>=? AND created_at<?
                    """, from,end,from,end,from,end));
            String completed = """
                     FROM market_order o LEFT JOIN payment_detail d ON d.order_id=o.order_id AND d.status='PAID'
                     WHERE o.status='COMPLETED' AND o.completed_at>=? AND o.completed_at<?
                    """;
            String totals = """
                    COUNT(*) AS "Hoàn thành", COALESCE(SUM(o.item_amount),0) AS "GMV (đ)",
                    COALESCE(SUM(d.fee_amount),0) AS "Phí sàn (đ)",
                    COALESCE(SUM(CASE WHEN o.payment_method='COD' THEN o.item_amount ELSE 0 END),0) AS "COD (đ)",
                    COALESCE(SUM(CASE WHEN o.payment_method='BANK_TRANSFER' THEN o.item_amount ELSE 0 END),0) AS "Chuyển khoản (đ)"
                    """;
            data.put("Giao dịch hoàn thành", rows(c, "SELECT " + totals + completed, from,end));
            data.put("Biến động giao dịch", rows(c, "SELECT TO_CHAR(o.completed_at, ?) AS \"Kỳ\", " + totals
                    + completed + " GROUP BY 1 ORDER BY 1", pattern,from,end));
            data.put("Hoàn trả", rows(c, """
                    SELECT COUNT(*) AS "Số đơn", COALESCE(SUM(CASE WHEN decision='REFUND' THEN item_amount ELSE 0 END),0) AS "Hoàn chuyển khoản (đ)",
                        COALESCE(SUM(CASE WHEN decision='COD_RETURN' THEN item_amount ELSE 0 END),0) AS "Đối soát COD (đ)"
                    FROM order_dispute JOIN market_order USING(order_id)
                    WHERE decision IN ('REFUND','COD_RETURN') AND decided_at>=? AND decided_at<?
                    """, from,end));
            data.put("Trạng thái đơn tạo trong kỳ", rows(c, """
                    SELECT status AS "Trạng thái", COUNT(*) AS "Số đơn" FROM market_order
                    WHERE created_at>=? AND created_at<? GROUP BY status ORDER BY 2 DESC
                    """, from,end));
            data.put("Tin mới theo danh mục", rows(c, """
                    SELECT category_name AS "Danh mục", COUNT(*) AS "Số tin" FROM product p JOIN category USING(category_id)
                    WHERE p.created_at>=? AND p.created_at<? GROUP BY category_id,category_name ORDER BY 2 DESC
                    """, from,end));
            String ranking = """
                    , SUM(o.quantity) AS "Đã bán", SUM(o.item_amount) AS "GMV (đ)"
                    FROM market_order o JOIN product p USING(product_id) JOIN app_user u ON u.user_id=o.seller_id
                    JOIN category k ON k.category_id=p.category_id
                    WHERE o.status='COMPLETED' AND o.completed_at>=? AND o.completed_at<?
                    GROUP BY 1,2 ORDER BY 3 DESC,4 DESC,1 LIMIT 10
                    """;
            data.put("Top sản phẩm", rows(c, "SELECT p.product_id AS \"Mã\", p.title AS \"Sản phẩm\"" + ranking, from,end));
            data.put("Top người bán", rows(c, "SELECT u.user_id AS \"Mã\", u.username AS \"Người bán\"" + ranking, from,end));
            data.put("Top danh mục", rows(c, "SELECT k.category_id AS \"Mã\", k.category_name AS \"Danh mục\"" + ranking, from,end));
            return new Report(from,to,data);
        });
    }
}
