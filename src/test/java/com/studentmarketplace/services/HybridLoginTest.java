package com.studentmarketplace.services;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;

@SpringBootTest(properties = {"marketplace.auth-mode=hybrid", "GOOGLE_CLIENT_ID=test", "GOOGLE_CLIENT_SECRET=test"})
@EnabledIfEnvironmentVariable(named="DB_URL", matches="jdbc:mysql://127[.]0[.]0[.]1:3306/market_test_[a-f0-9]{32}")
class HybridLoginTest {
    @Autowired AuthService auth;

    @Test void bothMethodsEnabled() throws Exception {
        assertTrue(auth.mode.googleEnabled());
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("192.0.2.72");
        assertEquals(AuthService.LoginResult.SUCCESS, auth.login(request, "minh_anh_mau", "ChoSinhVien2026!").result());
    }
}
