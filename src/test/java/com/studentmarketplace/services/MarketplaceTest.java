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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import com.studentmarketplace.repositories.DatabaseConnection;

@SpringBootTest
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@EnabledIfEnvironmentVariable(named="DB_URL", matches="jdbc:mysql://127[.]0[.]0[.]1:3306/market_test_[a-f0-9]{32}")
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
        return mvc.perform(post("/api/auth/login").session(session).header("X-CSRF-TOKEN", token)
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
        execute("CREATE TRIGGER fail_history BEFORE INSERT ON order_status_history FOR EACH ROW SIGNAL SQLSTATE '45000'");
        try {
            assertThrows(SQLException.class, () -> trades.expire(id));
            assertEquals(8, stock());
            assertEquals(1, number("SELECT status='PENDING' FROM payment_code WHERE order_id=" + id));
        } finally { execute("DROP TRIGGER fail_history"); }
        assertEquals(1, number("SELECT COUNT(*) FROM market_order WHERE payment_due_at=accepted_at+INTERVAL 30 MINUTE AND stock_reserved_on_accept=0"));
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var other = pool.submit(() -> { job.run(); return true; });
            job.run();
            other.get();
        }
        job.run();
        assertEquals(10, stock());
        assertEquals(1, number("SELECT COUNT(*) FROM market_order WHERE status='EXPIRED' AND stock_reserved_on_accept=0"));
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
        execute("UPDATE login_attempt SET blocked_until=NOW() WHERE attempt_key LIKE 'user:%'");
        login("gia_huy_mau", "ChoSinhVien2026!").andExpect(status().isOk());
        assertEquals(5, number("SELECT failures FROM login_attempt WHERE attempt_key LIKE 'ip:%'"));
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
        execute("UPDATE market_order SET payment_due_at=NOW()+INTERVAL 3 MINUTE WHERE order_id=" + id);
        var first = new TradeService(new SimulatedPaymentService("test-key"), new WalletService(), 30);
        var second = new TradeService(new SimulatedPaymentService("test-key"), new WalletService(), 30);
        var original = first.issuePaymentCode(buyer, id);
        var replacement = first.issuePaymentCode(buyer, id);
        assertEquals(original.expiresAt(), replacement.expiresAt());
        assertEquals(2, number("SELECT COUNT(*) FROM payment_code JOIN market_order USING(order_id) WHERE expires_at=payment_due_at AND order_id=" + id));
        assertThrows(IllegalArgumentException.class, () -> second.act(buyer, id, "PAY", null, original.code()));
        second.act(buyer, id, "PAY", null, replacement.code());
    }
    @Test @Order(7) void writesWithSessionToken() throws Exception {
        mvc.perform(get("/js/marketplace.js")).andExpect(status().isOk());
        mvc.perform(get("/marketplace")).andExpect(status().isOk());
        loadToken();
        login("gia_huy_mau", "ChoSinhVien2026!").andExpect(status().isOk());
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
        mvc.perform(post("/api/admin/fee-rules").session(session).header("X-CSRF-TOKEN", token)
                .contentType("application/json").content("{\"rate\":0.02,\"effectiveFrom\":\"2030-01-01T00:00:00\"}"))
                .andExpect(status().isCreated());
    }
}
