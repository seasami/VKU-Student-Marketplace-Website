package com.studentmarketplace.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.sql.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import com.studentmarketplace.repositories.DatabaseConnection;

@SpringBootTest(properties = {"GOOGLE_CLIENT_ID=test", "GOOGLE_CLIENT_SECRET=test"})
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@EnabledIfEnvironmentVariable(named="DB_URL", matches="jdbc:postgresql://127[.]0[.]0[.]1:[0-9]+/market_test_[a-f0-9]{32}")
class MarketplaceTest {
    @Autowired WebApplicationContext context;
    @Autowired TradeService trades;
    @Autowired OrderExpiryJob job;
    Connection db;
    MockMvc mvc;
    MockHttpSession session;
    String token;
    long buyer, seller, product;

    @BeforeEach void setup() throws Exception {
        db = DatabaseConnection.getConnection();
        buyer = number("SELECT buyer_id FROM market_order LIMIT 1");
        seller = number("SELECT seller_id FROM market_order LIMIT 1");
        product = number("SELECT product_id FROM market_order LIMIT 1");
        execute("DELETE FROM login_attempt");
        execute("UPDATE product SET status='ACTIVE', stock_quantity=10 WHERE product_id=" + product);
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        session = new MockHttpSession();
    }

    @AfterEach void close() throws SQLException { db.close(); }

    long number(String sql) throws SQLException {
        try (var statement = db.createStatement(); var rows = statement.executeQuery(sql)) {
            assertTrue(rows.next());
            if (rows.getObject(1) instanceof Boolean flag) return flag ? 1 : 0;
            return rows.getLong(1);
        }
    }

    void execute(String sql) throws SQLException {
        try (var statement = db.createStatement()) { statement.executeUpdate(sql); }
    }

    long stock() throws SQLException {
        return number("SELECT stock_quantity FROM product WHERE product_id=" + product);
    }

    long reserve() throws Exception {
        execute("UPDATE product SET stock_quantity=10 WHERE product_id=" + product);
        long id = trades.create(buyer, product, 2, "BANK_TRANSFER");
        trades.act(seller, id, "ACCEPT", null, null);
        assertEquals(8, stock());
        return id;
    }

    void due(long id) throws SQLException {
        execute("UPDATE market_order SET payment_due_at=NOW() WHERE order_id=" + id);
    }

    @Test void saveAndRemoveFavorite() throws Exception {
        long student = number("SELECT user_id FROM app_user WHERE username='gia_huy_mau'");
        long listing = number("""
                SELECT p.product_id FROM product p
                JOIN category c ON c.category_id=p.category_id AND c.status='ACTIVE'
                JOIN app_user u ON u.user_id=p.seller_id AND u.status='ACTIVE'
                WHERE p.status='ACTIVE' AND p.stock_quantity>0 AND p.seller_id<>%1$d
                AND NOT EXISTS (SELECT 1 FROM favorite WHERE user_id=%1$d AND product_id=p.product_id)
                LIMIT 1
                """.formatted(student));
        loadToken();
        login("gia_huy_mau", "ChoSinhVien2026!").andExpect(status().isOk());
        String api = "/api/marketplace/favorites";
        String item = api + "/" + listing;
        mvc.perform(put(item).session(session).header("X-CSRF-TOKEN", token)).andExpect(status().isNoContent());
        mvc.perform(get("/marketplace/favorites").session(session)).andExpect(status().isOk());
        mvc.perform(get(api).session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", org.hamcrest.Matchers.hasItem(Long.toString(listing))));
        mvc.perform(delete(item).session(session).header("X-CSRF-TOKEN", token)).andExpect(status().isNoContent());
        assertEquals(0, number("SELECT COUNT(*) FROM favorite WHERE user_id=" + student + " AND product_id=" + listing));
    }

    @Test void listingSort() throws Exception {
        var products = new com.studentmarketplace.repositories.ProductRepository();
        for (String sort : java.util.List.of("price_asc", "price_desc", "oldest", "newest")) {
            var rows = products.searchListings(null, null, null, null, null, sort, 10, 0);
            assertTrue(rows.size() >= 2);
            assertEquals(rows.get(1).product().getProductId(),
                    products.searchListings(null, null, null, null, null, sort, 1, 1).getFirst().product().getProductId());
            for (int i = 1; i < rows.size(); i++) {
                var left = rows.get(i - 1).product();
                var right = rows.get(i).product();
                int comparison = sort.startsWith("price")
                        ? left.getPrice().compareTo(right.getPrice())
                        : left.getCreatedAt().compareTo(right.getCreatedAt());
                assertTrue(sort.equals("price_asc") || sort.equals("oldest") ? comparison <= 0 : comparison >= 0);
            }
        }
        assertThrows(IllegalArgumentException.class,
                () -> products.searchListings(null, null, null, null, null, "unknown", 10, 0));
    }

    @Test @Order(1) void paymentAndExpiry() throws Exception {
        for (boolean overdue : new boolean[]{true, false}) {
            long id = reserve();
            String code = trades.issuePaymentCode(buyer, id).code();
            if (overdue) due(id);
            var gate = new CyclicBarrier(2);
            try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
                var payment = pool.submit(() -> {
                    gate.await();
                    trades.act(buyer, id, "PAY", null, code);
                    return true;
                });
                gate.await();
                trades.expire(id);
                if (overdue) assertInstanceOf(IllegalStateException.class,
                        assertThrows(ExecutionException.class, payment::get).getCause());
                else assertTrue(payment.get());
            }
            assertEquals(overdue ? 10 : 8, stock());
            assertEquals(1, number("SELECT status='" + (overdue ? "EXPIRED" : "AWAITING_CONFIRMATION")
                    + "' FROM market_order WHERE order_id=" + id));
        }
    }

    void loadToken() throws Exception {
        String html = mvc.perform(get("/login").session(session)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        token = html.split("data-csrf=\"")[1].split("\"")[0];
    }

    org.springframework.test.web.servlet.ResultActions login(String username, String password) throws Exception {
        return mvc.perform(post("/api/auth/internal/login").session(session).header("X-CSRF-TOKEN", token)
                .contentType("application/json").content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"));
    }

    @Test @Order(2) void validTokenWrongRole() throws Exception {
        loadToken();
        login("gia_huy_mau", "ChoSinhVien2026!").andExpect(status().isOk());
        mvc.perform(delete("/api/admin/fee-rules/1").session(session).header("X-CSRF-TOKEN", token))
                .andExpect(status().isForbidden()).andExpect(result ->
                        assertInstanceOf(SecurityException.class, result.getResolvedException()));
    }

    @Test @Order(3) void rollbackAndRetry() throws Exception {
        long id = reserve();
        String code = trades.issuePaymentCode(buyer, id).code();
        due(id);
        assertThrows(IllegalStateException.class, () -> trades.issuePaymentCode(buyer, id));
        assertThrows(IllegalStateException.class, () -> trades.act(buyer, id, "PAY", null, code));
        execute("CREATE FUNCTION fail_history() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN RAISE EXCEPTION 'test failure'; END; $$; CREATE TRIGGER fail_history BEFORE INSERT ON order_status_history FOR EACH ROW EXECUTE FUNCTION fail_history()");
        try {
            assertThrows(SQLException.class, () -> trades.expire(id));
            assertEquals(8, stock());
            assertEquals(1, number("SELECT status='PENDING' FROM payment_code WHERE order_id=" + id));
        } finally { execute("DROP TRIGGER fail_history ON order_status_history; DROP FUNCTION fail_history()"); }
        assertEquals(1, number("SELECT COUNT(*) FROM market_order WHERE payment_due_at=accepted_at+INTERVAL '30 MINUTE' AND stock_reserved_on_accept=FALSE"));
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var other = pool.submit(() -> { job.run(); return true; });
            job.run();
            other.get();
        }
        job.run();
        assertEquals(10, stock());
        assertEquals(1, number("SELECT COUNT(*) FROM market_order WHERE status='EXPIRED' AND stock_reserved_on_accept=FALSE"));
        assertEquals(1, number("SELECT COUNT(*) FROM order_status_history WHERE new_status='EXPIRED' AND order_id=" + id));
        assertEquals(1, number("SELECT status<>'PENDING' FROM payment_code WHERE order_id=" + id));
    }

    @Test @Order(4) void csrfAndLimits() throws Exception {
        loadToken();
        login("gia_huy_mau", "ChoSinhVien2026!").andExpect(status().isOk());
        var loggedIn = session;
        session = new MockHttpSession();
        loadToken();
        mvc.perform(post("/api/auth/logout").session(loggedIn).header("X-CSRF-TOKEN", token))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/logout").session(loggedIn)).andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/logout").session(loggedIn).header("X-CSRF-TOKEN", "bad")).andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/logout").header("X-CSRF-TOKEN", token)).andExpect(status().isForbidden());
        for (int i=0; i<5; i++) login(i%2==0 ? "GIA_HUY_MAU" : "gia_huy_mau", "wrong").andExpect(status().isUnauthorized());
        login("gia_huy_mau", "ChoSinhVien2026!").andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"));
        execute("UPDATE login_attempt SET blocked_until=NOW() WHERE attempt_key ILIKE 'user:%'");
        login("gia_huy_mau", "ChoSinhVien2026!").andExpect(status().isOk());
        assertEquals(5, number("SELECT failures FROM login_attempt WHERE attempt_key ILIKE 'ip:%'"));
        mvc.perform(post("/api/auth/logout").session(session).contentType("application/json")
                .header("X-CSRF-TOKEN", token)).andExpect(status().isNoContent());
    }
    @Test @Order(5) void concurrentLimits() throws Exception {
        var limits = new LoginAttemptService(3, 5, 600, 60);
        var user = new com.studentmarketplace.repositories.UserRepository().findByUsername("gia_huy_mau").orElseThrow();
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var requests = new java.util.ArrayList<Future<LoginAttemptService.Result>>();
            for (int i = 0; i < 9; i++) {
                String ip = "192.0.2." + i;
                requests.add(pool.submit(() -> limits.verify(ip, user, "wrong")));
            }
            int blocked = 0;
            for (var request : requests) if (request.get().retryAfter() > 0) blocked++;
            assertEquals(4, blocked);
            requests.clear();
            for (int i = 0; i < 7; i++) requests.add(pool.submit(() -> limits.verify("192.0.2.20", null, "wrong")));
            blocked = 0;
            for (var request : requests) if (request.get().retryAfter() > 0) blocked++;
            assertEquals(4, blocked);
        }
    }

    @Test @Order(6) void reissueAndRestart() throws Exception {
        long id = reserve();
        execute("UPDATE market_order SET payment_due_at=NOW()+INTERVAL '3 MINUTE' WHERE order_id=" + id);
        var first = new TradeService(new SimulatedPaymentService("test-key"), new WalletService(), 30);
        var second = new TradeService(new SimulatedPaymentService("test-key"), new WalletService(), 30);
        var original = first.issuePaymentCode(buyer, id);
        var replacement = first.issuePaymentCode(buyer, id);
        assertEquals(original.expiresAt(), replacement.expiresAt());
        assertEquals(2, number("SELECT COUNT(*) FROM payment_code JOIN market_order USING(order_id) WHERE expires_at=payment_due_at AND order_id=" + id));
        assertThrows(IllegalArgumentException.class, () -> second.act(buyer, id, "PAY", null, original.code()));
        second.act(buyer, id, "PAY", null, replacement.code());
    }
    @Test void homeNavigation() throws Exception {
        mvc.perform(get("/")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/index"));
        mvc.perform(get("/index")).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("href=\"/marketplace\"")));
    }

    private void checkSettings(String profile, boolean student) throws Exception {
        String page = mvc.perform(get(profile).session(session)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(page.contains("data-avatar-form"));
        assertTrue(page.contains("href=\"/account/settings\""));
        assertFalse(page.contains("data-rename"));
        assertFalse(page.contains("href=\"/account/password\""));
        String settings = mvc.perform(get("/account/settings").session(session)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertEquals(!student, settings.contains("<strong>Vai trò</strong>"));
        assertFalse(settings.contains("data-avatar-form"));
        assertTrue(settings.contains("id=\"password-dialog\""));
        assertTrue(settings.contains("data-password-form"));
        assertEquals(student, settings.contains("id=\"rename-dialog\""));
        assertEquals(student, settings.contains("data-rename"));
        assertEquals(student, settings.contains("id=\"google-link\""));
    }

    @Test @Order(7) void writesWithSessionToken() throws Exception {
        mvc.perform(get("/js/marketplace.js")).andExpect(status().isOk());
        mvc.perform(get("/marketplace")).andExpect(status().isOk());
        loadToken();
        login("gia_huy_mau", "ChoSinhVien2026!").andExpect(status().isOk());
        mvc.perform(get("/account/settings")).andExpect(redirectedUrl("/login"));
        checkSettings("/student-profile", true);
        for (String path : java.util.List.of("/student-profile", "/student-profile/selling", "/student-profile/reviews")) {
            mvc.perform(get(path).session(session)).andExpect(status().isOk())
                    .andExpect(content().string(org.hamcrest.Matchers.containsString("class=\"profile-tabs\"")))
                    .andExpect(content().string(org.hamcrest.Matchers.containsString("aria-current=\"page\"")));
        }
        String html = mvc.perform(get("/marketplace").session(session)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        token = html.split("data-csrf=\"")[1].split("\"")[0];
        mvc.perform(post("/api/marketplace/orders").session(session).header("X-CSRF-TOKEN", token)
                .contentType("application/json").content("""
                        {"productId":"%d","quantity":1,"paymentMethod":"COD"}
                        """.formatted(product))).andExpect(status().isCreated());
        long id = number("SELECT MAX(order_id) FROM market_order");
        mvc.perform(post("/api/marketplace/orders/" + id + "/messages").session(session)
                .header("X-CSRF-TOKEN", token).contentType("application/json")
                .content("{\"body\":\"Xin chào\"}")).andExpect(status().isNoContent());
        var image = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(32, 32, 1), "png", image);
        mvc.perform(multipart(org.springframework.http.HttpMethod.PUT, "/api/account/avatar")
                .file("image", image.toByteArray()).session(session).header("X-CSRF-TOKEN", token))
                .andExpect(status().isNoContent());
        session = new MockHttpSession();
        loadToken();
        login("quan_tri_mau", "ChoSinhVien2026!").andExpect(status().isOk());
        checkSettings("/admin-profile", false);
        mvc.perform(post("/api/admin/fee-rules").session(session).header("X-CSRF-TOKEN", token)
                .contentType("application/json").content("{\"rate\":0.02,\"effectiveFrom\":\"2030-01-01T00:00:00\"}"))
                .andExpect(status().isCreated());
    }
    @Autowired AdministrationService management;
    @Autowired NotificationService notifications;

    long adminLogin() throws Exception {
        session = new MockHttpSession();
        loadToken();
        login("quan_tri_mau","ChoSinhVien2026!").andExpect(status().isOk())
                .andExpect(jsonPath("$.nextPage").value("/admin"));
        return number("SELECT user_id FROM app_user WHERE username='quan_tri_mau'");
    }

    org.springframework.test.web.servlet.ResultActions change(String endpoint, String json) throws Exception {
        return mvc.perform(put("/api/admin/" + endpoint).session(session).header("X-CSRF-TOKEN",token)
                .contentType("application/json").content(json));
    }

    long claim(long id) throws Exception {
        trades.dispute(buyer,id,"Thiếu hàng","Đã nhận một món thay vì hai.");
        return number("SELECT dispute_id FROM order_dispute WHERE decision IS NULL AND order_id=" + id);
    }

    @Test @Order(8) void disputesAndLedger() throws Exception {
        long admin = adminLogin();
        long id = reserve();
        assertThrows(IllegalStateException.class, () -> claim(id));
        trades.act(buyer,id,"PAY",null,trades.issuePaymentCode(buyer,id).code());
        long first = claim(id);
        assertThrows(IllegalStateException.class, () -> trades.act(seller,id,"CONFIRM",null,null));
        trades.resolve(admin,id,new TradeService.Decision(""+first,"DISMISS","Tiếp tục",false));
        long dispute = claim(id);
        assertThrows(IllegalStateException.class, () ->
                trades.resolve(admin,id,new TradeService.Decision(""+first,"COMPLETE","Cũ",false)));
        var refund = new TradeService.Decision(""+dispute,"REFUND","Nhận lại đủ hàng",true);
        execute("CREATE FUNCTION fail_audit() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN RAISE EXCEPTION 'test failure'; END; $$; CREATE TRIGGER fail_audit BEFORE INSERT ON admin_audit FOR EACH ROW EXECUTE FUNCTION fail_audit()");
        try {
            assertThrows(SQLException.class, () -> trades.resolve(admin,id,refund));
            assertEquals(8,stock());
            assertEquals(1,number("SELECT status='PAID' FROM payment_detail WHERE order_id=" + id));
        } finally { execute("DROP TRIGGER fail_audit ON admin_audit; DROP FUNCTION fail_audit()"); }
        var gate = new CyclicBarrier(2);
        Callable<Boolean> decide = () -> {
            gate.await();
            try {
                trades.resolve(admin,id,refund);
                return true;
            } catch (IllegalStateException conflict) { return false; }
        };
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var a = pool.submit(decide);
            var b = pool.submit(decide);
            assertNotEquals(a.get(),b.get());
        }
        assertEquals(10,stock());
        assertEquals(1,number("SELECT status='REFUNDED' FROM payment_detail WHERE order_id=" + id));
        assertEquals(0,number("SELECT COUNT(*) FROM wallet_transaction WHERE order_id=" + id));
        long completed = reserve();
        trades.act(buyer,completed,"PAY",null,trades.issuePaymentCode(buyer,completed).code());
        long open = claim(completed);
        mvc.perform(post("/api/admin/orders/" + completed + "/decision").session(session).header("X-CSRF-TOKEN",token)
                .contentType("application/json").content("""
                        {"disputeId":"%d","action":"COMPLETE","note":"Đủ bằng chứng"}
                        """.formatted(open))).andExpect(result -> assertEquals(204, result.getResponse().getStatus(),
                        result.getResponse().getContentAsString()));
        assertEquals(1,number("SELECT COUNT(*) FROM wallet_transaction WHERE transaction_type='SALE_CREDIT' AND order_id=" + completed));
        assertEquals(1,number("SELECT completed_by_admin IS NOT NULL AND buyer_confirmed_at IS NULL FROM market_order WHERE order_id=" + completed));
        assertThrows(IllegalStateException.class, () -> claim(completed));
        long cod = trades.create(buyer,product,2,"COD");
        trades.act(seller,cod,"ACCEPT",null,null);
        trades.act(buyer,cod,"PAY",null,null);
        String cash = Long.toString(claim(cod));
        assertThrows(IllegalArgumentException.class, () ->
                trades.resolve(admin,cod,new TradeService.Decision(cash,"REFUND","Sai phương thức",false)));
        trades.resolve(admin,cod,new TradeService.Decision(cash,"COD_RETURN","Đối soát riêng",false));
        assertEquals(6,stock());
        assertEquals(0,number("SELECT COUNT(*) FROM payment_detail WHERE order_id=" + cod));
    }

    @Test @Order(9) void moderationAndUnlock() throws Exception {
        long admin = adminLogin();
        String lock = """
                {"status":"LOCKED","reason":"Tạm khóa để kiểm tra","days":3}
                """;
        change("accounts/" + admin + "/status",lock).andExpect(status().isBadRequest());
        String endpoint = "accounts/" + seller + "/status";
        change(endpoint,"{\"status\":\"LOCKED\"}").andExpect(status().isBadRequest());
        change(endpoint,lock).andExpect(status().isNoContent());
        assertEquals(1,number("SELECT status='LOCKED' AND locked_until>NOW() FROM app_user WHERE user_id=" + seller));
        execute("UPDATE app_user SET locked_until=NOW() WHERE user_id=" + seller);
        management.unlockExpired();
        assertEquals(1,number("SELECT status='ACTIVE' AND locked_until IS NULL FROM app_user WHERE user_id=" + seller));
        change("listings/" + product + "/status","{\"status\":\"REMOVED\"}").andExpect(status().isBadRequest());
        change("listings/" + product + "/status","{\"status\":\"REMOVED\",\"reason\":\"Vi phạm\"}").andExpect(status().isNoContent());
        var notices = notifications.list(seller).items().stream().filter(i -> i.kind().equals("NOTICE")).toList();
        assertEquals(2,notices.size());
        notifications.markRead(seller,"NOTICE",Long.valueOf(notices.getFirst().id()));
        assertEquals(1,number("SELECT COUNT(*) FROM moderation_notice WHERE read_at IS NOT NULL AND user_id=" + seller));
        change(endpoint,"{\"status\":\"LOCKED\",\"reason\":\"Khóa lâu dài\"}").andExpect(status().isNoContent());
        assertEquals(1,number("SELECT locked_until IS NULL FROM app_user WHERE user_id=" + seller));
        change(endpoint,"{\"status\":\"ACTIVE\"}").andExpect(status().isNoContent());
    }

    @Test @Order(10) void adminViewsAndExports() throws Exception {
        String stats = "/api/admin/statistics?from=2024-01-01&to=2033-12-31&interval=month";
        loadToken();
        login("gia_huy_mau","ChoSinhVien2026!").andExpect(status().isOk());
        mvc.perform(get(stats).session(session)).andExpect(status().isForbidden());
        mvc.perform(get("/admin").session(session)).andExpect(redirectedUrl("/access-denied"));
        adminLogin();
        String dashboard = mvc.perform(get("/admin").session(session)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(dashboard.contains("data-admin-panel"));
        assertTrue(dashboard.contains("data-logout"));
        assertFalse(dashboard.contains("store-search"));
        mvc.perform(get("/admin/manage").session(session)).andExpect(status().isOk());
        long id = number("SELECT MAX(order_id) FROM market_order");
        for (String path : new String[]{"audit","disputes","orders?q="+id,"orders/"+id,"accounts/"+seller}) {
            mvc.perform(get("/api/admin/"+path).session(session)).andExpect(status().isOk());
        }
        mvc.perform(get(stats).session(session)).andExpect(status().isOk());
        var report = new com.studentmarketplace.repositories.StatisticsRepository().report(
                java.time.LocalDate.of(2024,1,1),java.time.LocalDate.of(2033,12,31),"month");
        var totals = report.sections().get("Giao dịch hoàn thành").getFirst();
        assertEquals(number("SELECT SUM(item_amount) FROM market_order WHERE status='COMPLETED'"),
                ((Number) totals.get("GMV (đ)")).longValue());
        var excel = mvc.perform(get(stats+"&format=xlsx").session(session)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (var book = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(excel))) {
            assertEquals(report.sections().size(),book.getNumberOfSheets());
        }
        var pdf = mvc.perform(get(stats+"&format=pdf").session(session)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (var document = org.apache.pdfbox.Loader.loadPDF(pdf)) {
            assertTrue(new org.apache.pdfbox.text.PDFTextStripper().getText(document).contains("Giao dịch hoàn thành"));
        }
    }
    @Test @Order(11) void auditedManagementActions() throws Exception {
        long admin = adminLogin();
        String category = """
                {"name":"Danh mục kiểm thử","status":"ACTIVE"}
                """;
        mvc.perform(post("/api/admin/categories").session(session).header("X-CSRF-TOKEN",token)
                .contentType("application/json").content(category)).andExpect(status().isCreated());
        long key = number("SELECT MAX(category_id) FROM category");
        change("categories/" + key,category.replace("ACTIVE","INACTIVE")).andExpect(status().isNoContent());
        mvc.perform(delete("/api/admin/categories/" + key).session(session).header("X-CSRF-TOKEN",token))
                .andExpect(status().isNoContent());
        assertEquals(3,number("SELECT COUNT(*) FROM admin_audit WHERE action_name ILIKE 'CATEGORY_%' AND actor_id=" + admin));
        mvc.perform(post("/api/admin/accounts").session(session).header("X-CSRF-TOKEN",token)
                .contentType("application/json").content("""
                        {"username":"temporary","email":"temporary@vku.udn.vn","password":"Temporary123!","role":"MODERATOR"}
                        """)).andExpect(status().isCreated());
        long id = number("SELECT user_id FROM app_user WHERE username='temporary'");
        change("accounts/" + id + "/status","{\"status\":\"DISABLED\"}").andExpect(status().isNoContent());
        mvc.perform(delete("/api/admin/accounts/" + id).session(session).header("X-CSRF-TOKEN",token))
                .andExpect(status().isNoContent());
        assertEquals(3,number("SELECT COUNT(*) FROM admin_audit WHERE action_name ILIKE 'ACCOUNT_%' AND target_id=" + id));
        assertEquals(0,number("SELECT COUNT(*) FROM admin_audit WHERE detail ILIKE '%Temporary123!%'"));
        execute("INSERT INTO report(reporter_id,target_type,target_user_id,reason) VALUES (" + buyer + ",'USER'," + seller + ",'Kiểm thử')");
        long report = number("SELECT MAX(report_id) FROM report");
        change("reports/" + report,"{\"status\":\"RESOLVED\",\"note\":\"Đã giải quyết\"}").andExpect(status().isNoContent());
        assertEquals(1,number("SELECT COUNT(*) FROM admin_audit WHERE action_name='REPORT_RESOLVED' AND target_id=" + report));
    }

    @Test @Order(12) void adminNotificationInbox() throws Exception {
        String api = "/api/admin/notifications";
        loadToken();
        login("gia_huy_mau","ChoSinhVien2026!").andExpect(status().isOk());
        mvc.perform(get(api).session(session)).andExpect(status().isForbidden());
        mvc.perform(put(api + "/read").session(session).header("X-CSRF-TOKEN",token))
                .andExpect(status().isForbidden());

        long admin = adminLogin();
        execute("INSERT INTO report(reporter_id,target_type,target_user_id,reason) "
                + "SELECT user_id,'USER'," + admin + ",'Kiểm thử' FROM app_user WHERE role='STUDENT' LIMIT 3");
        long report = number("SELECT MAX(report_id) FROM report");
        mvc.perform(get(api).session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.kind == 'RISK')]").isNotEmpty());
        String read = api + "/REPORT/" + report + "/read";
        mvc.perform(put(read).session(session)).andExpect(status().isForbidden());
        for (int i = 0; i < 2; i++) {
            mvc.perform(put(read).session(session).header("X-CSRF-TOKEN",token)).andExpect(status().isNoContent());
        }
        assertEquals(1, number("SELECT COUNT(*) FROM admin_notification_read WHERE admin_id=" + admin
                + " AND event_kind='REPORT' AND event_id=" + report));
        execute("UPDATE report SET status='DISMISSED' WHERE report_id=" + report);
        mvc.perform(get(api).session(session)).andExpect(jsonPath("$.items[?(@.kind == 'RISK')]").isEmpty());
        mvc.perform(put(api + "/read").session(session).header("X-CSRF-TOKEN",token))
                .andExpect(status().isNoContent());
        mvc.perform(get(api).session(session)).andExpect(jsonPath("$.unreadCount").value(0));
    }

    private org.springframework.test.web.servlet.ResultActions work(String path, String action) throws Exception {
        return mvc.perform(post("/api/moderation/" + path).session(session).header("X-CSRF-TOKEN",token)
                .contentType("application/json").content("{\"note\":\"Kiểm thử\",\"action\":\"" + action + "\"}"));
    }

    @Test @Order(13) void moderatorPermissionsAndCases() throws Exception {
        loadToken();
        login("mod","password123").andExpect(status().isOk()).andExpect(jsonPath("$.nextPage").value("/moderator"));
        checkSettings("/moderator/profile", false);
        mvc.perform(get("/moderator").session(session)).andExpect(status().isOk());
        mvc.perform(get("/admin").session(session)).andExpect(redirectedUrl("/access-denied"));
        for (String api : java.util.List.of("admin/statistics?from=2026-01-01&to=2026-01-31","admin/accounts",
                "admin/withdrawals","admin/notifications","moderation/team")) {
            mvc.perform(get("/api/"+api).session(session)).andExpect(status().isForbidden());
        }
        long admin = number("SELECT user_id FROM app_user WHERE role='ADMIN' LIMIT 1");
        work("ACCOUNT/"+admin,"LOCK").andExpect(status().isForbidden());
        work("ACCOUNT/"+buyer,"LOCK").andExpect(status().isBadRequest());
        work("ACCOUNT/"+buyer,"WARN").andExpect(status().isNoContent());
        execute("INSERT INTO report(reporter_id,target_type,target_user_id,reason) VALUES ("+buyer+",'USER',"+seller+",'Test')");
        long report = number("SELECT MAX(report_id) FROM report");
        work("REPORT/"+report,"ASSIGN").andExpect(status().isForbidden());
        work("REPORT/"+report,"CLAIM").andExpect(status().isNoContent());
        work("REPORT/"+report,"CLAIM").andExpect(status().isConflict());
        work("REPORT/"+report,"ESCALATED").andExpect(status().isNoContent());
        work("REPORT/"+report,"DISMISSED").andExpect(status().isConflict());
        work("PRODUCT/"+product,"HIDE_PRODUCT").andExpect(status().isNoContent());
        long penalty = number("SELECT MAX(audit_id) FROM moderation_penalty");
        assertEquals(1, number("SELECT moderation_hold FROM product WHERE product_id="+product));
        work("PENALTY/"+penalty,"REVOKE").andExpect(status().isForbidden());
        mvc.perform(get("/api/moderator/notifications").session(session)).andExpect(status().isOk());
        mvc.perform(put("/api/moderator/notifications/read").session(session).header("X-CSRF-TOKEN",token))
                .andExpect(status().isNoContent());
        adminLogin();
        change("reports/"+report,"{\"status\":\"RESOLVED\",\"note\":\"Đã xác minh\"}").andExpect(status().isNoContent());
        work("PENALTY/"+penalty,"REVOKE").andExpect(status().isNoContent());
        assertEquals(0, number("SELECT moderation_hold FROM product WHERE product_id="+product));
        mvc.perform(post("/api/admin/accounts").session(session).header("X-CSRF-TOKEN",token)
                .contentType("application/json").content("""
                        {"username":"mod_test","email":"modtest@example.com","password":"Sample123!","role":"MODERATOR"}
                        """)).andExpect(status().isCreated());
        assertEquals(1,number("SELECT COUNT(*) FROM app_user JOIN moderator USING(user_id) WHERE username='mod_test' AND role='MODERATOR'"));
    }

    @Test @Order(19) void separateModeratorProfiles() throws Exception {
        long admin = adminLogin();
        long mod = number("SELECT user_id FROM app_user WHERE username='mod'");
        assertEquals(0, number("SELECT COUNT(*) FROM admin JOIN app_user USING(user_id) WHERE role='MODERATOR'"));
        assertThrows(SQLException.class, () -> execute("INSERT INTO admin(user_id) VALUES (" + mod + ")"));
        assertThrows(SQLException.class, () -> execute("INSERT INTO moderator(user_id) VALUES (" + admin + ")"));
        mvc.perform(get("/api/moderators/me").session(session)).andExpect(status().isForbidden());
        mvc.perform(get("/api/moderation/team").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.moderator_code == 'MOD-DEMO')]").isNotEmpty());
        mvc.perform(get("/api/admin/accounts/" + mod).session(session))
                .andExpect(jsonPath("$.account.moderatorCode").value("MOD-DEMO"));
        mvc.perform(post("/api/admin/accounts").session(session).header("X-CSRF-TOKEN",token)
                .contentType("application/json").content("""
                        {"username":"mod_profile","email":"modprofile@example.com","password":"Sample123!","role":"MODERATOR"}
                        """)).andExpect(status().isCreated());
        long id = number("SELECT user_id FROM moderator JOIN app_user USING(user_id) WHERE username='mod_profile'");
        session = new MockHttpSession();
        loadToken();
        login("mod_profile","Sample123!").andExpect(jsonPath("$.nextPage").value("/moderator/profile"));
        mvc.perform(get("/moderator").session(session)).andExpect(redirectedUrl("/moderator/profile"));
        mvc.perform(get("/moderator/profile").session(session)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-profile=\"moderators\"")));
        mvc.perform(get("/api/admins/me").session(session)).andExpect(status().isForbidden());
        String data = """
                {"fullName":"An Nguyễn","gender":"OTHER","dob":"01/02/2000","moderatorCode":"MOD-TEST",
                 "department":"Kiểm duyệt","phone":"0900000887"}
                """;
        String path = "/api/moderators/" + id + "/profile";
        mvc.perform(put("/api/moderators/" + mod + "/profile").session(session).header("X-CSRF-TOKEN",token)
                .contentType("application/json").content(data)).andExpect(status().isForbidden());
        mvc.perform(put(path).session(session).contentType("application/json").content(data)).andExpect(status().isForbidden());
        mvc.perform(put(path).session(session).header("X-CSRF-TOKEN",token).contentType("application/json")
                .content(data.replace("MOD-TEST","MOD-DEMO"))).andExpect(status().isBadRequest());
        mvc.perform(put(path).session(session).header("X-CSRF-TOKEN",token).contentType("application/json")
                .content(data)).andExpect(status().isOk()).andExpect(jsonPath("$.nextPage").value("/moderator"));
        mvc.perform(get("/api/moderators/me").session(session)).andExpect(jsonPath("$.profile.moderatorCode").value("MOD-TEST"));
        mvc.perform(get("/moderator").session(session)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-moderator=\"true\"")));
        mvc.perform(post("/api/admin/orders/1/decision").session(session).header("X-CSRF-TOKEN",token)
                .contentType("application/json").content("{}")).andExpect(status().isForbidden());
        mvc.perform(delete("/api/admin/accounts/" + buyer).session(session).header("X-CSRF-TOKEN",token))
                .andExpect(status().isForbidden());
        session = new MockHttpSession();
        loadToken();
        login("gia_huy_mau","ChoSinhVien2026!").andExpect(status().isOk());
        mvc.perform(get("/api/moderators/me").session(session)).andExpect(status().isForbidden());
        mvc.perform(get("/api/moderation/accounts").session(session)).andExpect(status().isForbidden());
    }

    @Test @Order(15) void sellerReviewsAndSoldListings() throws Exception {
        var market = new MarketplaceService();
        var before = market.allSellerReviews(seller);
        long id = trades.create(buyer, product, 1, "COD");
        assertThrows(IllegalStateException.class, () -> trades.review(buyer, id, 5, null));
        trades.act(seller, id, "ACCEPT", null, null);
        trades.act(buyer, id, "PAY", null, null);
        trades.act(buyer, id, "CONFIRM", null, null);
        trades.act(seller, id, "CONFIRM", null, null);
        trades.review(buyer, id, 4, "Giao hàng đúng hẹn");
        trades.review(seller, id, 1, "Đánh giá người mua");
        assertEquals(4, trades.list(buyer).stream().filter(item -> item.id().equals(Long.toString(id)))
                .findFirst().orElseThrow().writtenReview().score());
        assertEquals(1, trades.list(seller).stream().filter(item -> item.id().equals(Long.toString(id)))
                .findFirst().orElseThrow().writtenReview().score());
        var page = market.sellerPage(seller).orElseThrow();
        assertEquals(before.total() + 1, page.reviews().total());
        assertTrue(page.reviews().items().stream()
                .anyMatch(item -> item.rating() == 4 && "Giao hàng đúng hẹn".equals(item.comment())));
        execute("UPDATE review SET hidden=TRUE WHERE order_id=" + id);
        var hidden = trades.list(buyer).stream().filter(item -> item.id().equals(Long.toString(id))).findFirst().orElseThrow();
        assertTrue(hidden.reviewed());
        assertNull(hidden.writtenReview());
        assertEquals(before.total(), market.allSellerReviews(seller).total());
        execute("UPDATE product SET status='SOLD' WHERE product_id=" + product);
        assertTrue(market.findListing(product, null).orElseThrow().sold());
        assertTrue(market.sellerPage(seller).orElseThrow().listings().stream()
                .anyMatch(item -> item.listing().id().equals(Long.toString(product)) && item.sold()));
        assertThrows(SellerListingService.ListingNotFoundException.class, () -> trades.create(buyer, product, 1, "COD"));
    }

    @Test @Order(14) void conversationImageRequiresParticipant() throws Exception {
        loadToken();
        login("gia_huy_mau","ChoSinhVien2026!").andExpect(status().isOk());
        long thread = number("""
                SELECT c.conversation_id FROM conversation c JOIN app_user u ON u.user_id=c.buyer_id
                JOIN app_user v ON v.user_id=c.seller_id WHERE u.username='gia_huy_mau'
                AND v.username='minh_anh_mau' AND c.status='OPEN' LIMIT 1
                """);
        String path = "/api/marketplace/conversations/" + thread + "/messages";
        var invalid = new MockMultipartFile("image","test.png","image/png",new byte[]{1,2,3});
        mvc.perform(multipart(path).file(invalid).session(session).header("X-CSRF-TOKEN",token))
                .andExpect(status().isBadRequest());
        var bytes = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(12,8,java.awt.image.BufferedImage.TYPE_INT_RGB),"png",bytes);
        var file = new MockMultipartFile("image","test.png","image/png",bytes.toByteArray());
        mvc.perform(multipart(path).file(file).session(session).header("X-CSRF-TOKEN",token))
                .andExpect(status().isNoContent());
        long message = number("SELECT MAX(message_id) FROM message WHERE image_data IS NOT NULL AND conversation_id="+thread);
        String url = "/api/marketplace/messages/" + message + "/image";
        mvc.perform(get(url).session(session)).andExpect(status().isOk()).andExpect(content().contentType("image/jpeg"));
        session = new MockHttpSession();
        loadToken();
        login("minh_anh_mau","ChoSinhVien2026!").andExpect(status().isOk());
        mvc.perform(get(url).session(session)).andExpect(status().isOk());
        session = new MockHttpSession();
        loadToken();
        login("thao_nguyen_mau","ChoSinhVien2026!").andExpect(status().isOk());
        mvc.perform(get(url).session(session)).andExpect(status().isNotFound());
        mvc.perform(multipart(path).file(file).session(session).header("X-CSRF-TOKEN",token))
                .andExpect(status().isNotFound());
    }
    @Test @Order(20) void moderatorCaseAssignmentsAndStudentLock() throws Exception {
        loadToken();
        login("mod","password123").andExpect(status().isOk());
        long mod = number("SELECT user_id FROM app_user WHERE username='mod'");
        execute("INSERT INTO support_ticket(requester_id,subject,description) VALUES (" + buyer + ",'Hỗ trợ','Kiểm thử')");
        long ticket = number("SELECT MAX(ticket_id) FROM support_ticket");
        work("SUPPORT/" + ticket,"CLAIM").andExpect(status().isNoContent());
        mvc.perform(post("/api/admin/support/" + ticket + "/actions").session(session).header("X-CSRF-TOKEN",token)
                .contentType("application/json").content("""
                        {"action":"RESOLVE","note":"Đã giải quyết"}
                        """)).andExpect(status().isNoContent());
        assertEquals(mod,number("SELECT assigned_admin_id FROM support_ticket WHERE ticket_id=" + ticket));
        long order = reserve();
        trades.act(buyer,order,"PAY",null,trades.issuePaymentCode(buyer,order).code());
        long dispute = claim(order);
        work("DISPUTE/" + dispute,"CLAIM").andExpect(status().isNoContent());
        work("DISPUTE/" + dispute,"ESCALATED").andExpect(status().isNoContent());
        assertEquals(mod,number("SELECT investigator_id FROM order_dispute WHERE decision IS NULL AND dispute_id=" + dispute));
        mvc.perform(post("/api/moderation/ACCOUNT/" + buyer).session(session).header("X-CSRF-TOKEN",token)
                .contentType("application/json").content("""
                        {"action":"LOCK","note":"Vi phạm","days":3}
                        """)).andExpect(status().isNoContent());
        assertEquals(1,number("SELECT status='LOCKED' AND locked_until>NOW() FROM app_user WHERE user_id=" + buyer));
        long penalty = number("SELECT MAX(audit_id) FROM moderation_penalty WHERE student_id=" + buyer);
        adminLogin();
        work("PENALTY/" + penalty,"REVOKE").andExpect(status().isNoContent());
        assertEquals(1,number("SELECT status='ACTIVE' FROM app_user WHERE user_id=" + buyer));
    }
}
