package com.studentmarketplace.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Instant;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;

@SpringBootTest(properties = {"GOOGLE_CLIENT_ID=test", "GOOGLE_CLIENT_SECRET=test"})
@EnabledIfEnvironmentVariable(named="DB_URL", matches="jdbc:postgresql://127[.]0[.]0[.]1:[0-9]+/market_test_[a-f0-9]{32}")
class LegacyLoginTest {
    @Autowired AuthService auth;

    @Autowired GoogleAccountService google;
    @Autowired WebApplicationContext context;

    private OidcIdToken token(String email) {
        return OidcIdToken.withTokenValue("test").subject("settings-" + email)
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(600))
                .claim("email", email).claim("hd", "vku.udn.vn").claim("email_verified", true).build();
    }

    @Test void linkGoogleFromSettings() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String email = "settings@vku.udn.vn";
        var id = GoogleAccountTest.createLegacyStudent("settingsuser", email, "Testing123!");
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("192.0.2.74");
        assertEquals(AuthService.LoginResult.SUCCESS, auth.login(request, "settingsuser", "Testing123!").result());
        var session = (MockHttpSession) request.getSession();
        var html = mvc.perform(get("/account/settings").session(session)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(html.contains("/account/google/link"));
        assertTrue(html.contains("name=\"_csrf\""));
        mvc.perform(post("/account/google/link").session(session)).andExpect(status().isForbidden());
        String location = mvc.perform(post("/account/google/link").session(session).with(csrf()))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        assertTrue(location.startsWith("https://accounts.google.com/"));
        String state = org.springframework.web.util.UriComponentsBuilder.fromUriString(location)
                .build().getQueryParams().getFirst("state");
        state = java.net.URLDecoder.decode(state, java.nio.charset.StandardCharsets.UTF_8);
        mvc.perform(get("/login/oauth2/code/google").session(session).param("state", state).param("error", "access_denied"))
                .andExpect(redirectedUrl("/account/settings?googleLink=cancelled#google-link"));
        assertEquals(id, auth.getCurrentUserId(request));
        google.startLink(request, "wrong-email");
        request.setParameter("state", "wrong-email");
        assertTrue(google.begin(request, token("other@vku.udn.vn")).contains("mismatch"));
        assertFalse(google.linkStatus(request).linked());
        assertEquals(id, auth.getCurrentUserId(request));
        google.startLink(request, "correct-email");
        request.setParameter("state", "correct-email");
        assertTrue(google.begin(request, token(email)).contains("googleLink=linked"));
        assertTrue(google.linkStatus(request).linked());
        assertEquals(id, auth.getCurrentUserId(request));
        assertThrows(SecurityException.class, () -> google.startLink(request, "again"));
        mvc.perform(get("/account/settings").session(session).param("googleLink", "linked"))
                .andExpect(status().isOk()).andExpect(content().string(
                        org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("/account/google/link"))));
        google.startReset(request, "recover");
        request.setParameter("state", "recover");
        assertEquals("/forgot-password?google", google.begin(request, token(email)));
        mvc.perform(get("/forgot-password").param("google", "").session(session)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("id=\"newPassword\"")))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("name=\"code\""))))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("id=\"send-code\""))));
        auth.resetPassword(request, null, null, "NewTesting123!");
        assertFalse(auth.googleVerified(request));
        assertEquals(id, auth.getCurrentUserId(request));
        assertThrows(SecurityException.class, () -> auth.resetPassword(request, null, null, "Testing123!"));
    }

    @Test void staffOnlyRecovery() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        mvc.perform(get("/forgot-password")).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("auth-panel recovery-panel")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-csrf=")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("id=\"send-code\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"code\"")));
        mvc.perform(post("/api/account/password/reset-code")).andExpect(status().isForbidden());
        class Mail extends PasswordResetMailer {
            String sent;
            Mail() { super(null, "test", "test", "test", "test"); }
            @Override public void send(String email, String code, String purpose) { sent = code; }
        }
        var mail = new Mail();
        var verification = new PasswordResetVerification(mail, java.time.Clock.systemUTC());
        var service = new AuthService(verification, null);
        var users = new com.studentmarketplace.repositories.UserRepository();
        for (String role : java.util.List.of("ADMIN", "MODERATOR", "STUDENT")) {
            String name = "recover" + role;
            String email = name + "@vku.udn.vn";
            var id = users.insert(new com.studentmarketplace.models.User(name, email, "OldTesting123!", role));
            var previous = new MockHttpServletRequest();
            service.startSession(previous, users.findById(id).orElseThrow());
            var request = new MockHttpServletRequest();
            mail.sent = null;
            service.requestReset(request, email);
            if (role.equals("STUDENT")) {
                assertNull(mail.sent);
                assertThrows(IllegalArgumentException.class, () -> service.resetPassword(request, email, "111111", "NewTesting123!"));
                continue;
            }
            assertNotNull(mail.sent);
            service.resetPassword(request, email, mail.sent, "NewTesting123!");
            assertTrue(service.getHeaderAccount(previous).isEmpty());
            assertTrue(com.studentmarketplace.utilities.PasswordUtil.verifyPassword("NewTesting123!", users.findById(id).orElseThrow().getPasswordHash()));
            assertThrows(IllegalArgumentException.class, () -> service.resetPassword(request, email, mail.sent, "AgainTesting123!"));
        }
    }

    @Test void googleRegistrationIgnoresInjectedPassword() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var request = new MockHttpServletRequest();
        assertEquals("/student-profile", google.begin(request, token("hybridnew@vku.udn.vn")));
        var session = (MockHttpSession) request.getSession();
        mvc.perform(get("/student-profile").session(session)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("newPassword"))));
        String profile = """
                {"fullName":"Mai Thu","gender":"FEMALE","dob":"01/01/2003","studentCode":"VKU009",
                 "faculty":"Khoa Kinh tế số","major":"Kinh tế","phone":"0900000092",
                 "newPassword":"Testing123!","confirmPassword":"Testing123!"}
                """;
        mvc.perform(put("/api/students/google/profile").session(session).with(csrf())
                .contentType("application/json").content(profile)).andExpect(status().isOk());
        assertEquals(AuthService.LoginResult.INVALID_CREDENTIALS, auth.login(new MockHttpServletRequest(), "hybridnew", "Testing123!").result());
    }

    @Test void resetExpiresAndLimitsAttempts() {
        class Mail extends PasswordResetMailer {
            String sent;
            Mail() { super(null, "test", "test", "test", "test"); }
            @Override public void send(String email, String code, String purpose) { sent = code; }
        }
        var mail = new Mail();
        var clock = java.time.Clock.systemUTC();
        var verification = new PasswordResetVerification(mail, clock);
        var session = new MockHttpSession();
        String email = "staff@example.com";
        verification.sendReset(session, email, true);
        var later = new PasswordResetVerification(mail, java.time.Clock.offset(clock, java.time.Duration.ofMinutes(11)));
        assertThrows(IllegalArgumentException.class, () -> later.consumeReset(session, email, mail.sent));
        later.sendReset(session, email, true);
        String wrong = "111111".equals(mail.sent) ? "222222" : "111111";
        for (int i = 0; i < 5; i++) {
            assertThrows(IllegalArgumentException.class, () -> later.consumeReset(session, email, wrong));
        }
        assertThrows(IllegalArgumentException.class, () -> later.consumeReset(session, email, mail.sent));
    }

    @Test void bothMethodsEnabled() throws Exception {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("192.0.2.72");
        assertEquals(AuthService.LoginResult.SUCCESS, auth.login(request, "minh_anh_mau", "ChoSinhVien2026!").result());
    }
}
