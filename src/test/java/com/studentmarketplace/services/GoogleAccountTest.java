package com.studentmarketplace.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Instant;
import java.util.concurrent.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import com.studentmarketplace.repositories.DatabaseConnection;
import com.studentmarketplace.repositories.UserRepository;

@SpringBootTest(properties = {"GOOGLE_CLIENT_ID=test", "GOOGLE_CLIENT_SECRET=test"})
@EnabledIfEnvironmentVariable(named="DB_URL", matches="jdbc:postgresql://127[.]0[.]0[.]1:[0-9]+/market_test_[a-f0-9]{32}")
class GoogleAccountTest {
    @Autowired GoogleAccountService google;
    @Autowired AuthService auth;
    @Autowired WebApplicationContext context;
    private final UserRepository users = new UserRepository();
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private MockMvc mvc;

    static Long createLegacyStudent(String name, String email, String password) throws Exception {
        try (var connection = DatabaseConnection.getConnection()) {
            var user = new com.studentmarketplace.models.User(name, email, password, "STUDENT");
            long id = new UserRepository().insert(connection, user);
            try (var profile = connection.prepareStatement("INSERT INTO student(user_id) VALUES (?)")) {
                profile.setLong(1, id);
                profile.executeUpdate();
            }
            return id;
        }
    }

    @Test void separateLoginPortals() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("auth-logo")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("auth-back")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/oauth2/authorization/google")))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("data-auth="))))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("name=\"password\""))));
        mvc.perform(get("/internal/login")).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-auth=\"internal/login\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-csrf=")))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("/oauth2/authorization/google"))));
        mvc.perform(post("/api/auth/login").with(csrf()).contentType("application/json")
                .content("{\"username\":\"mod\",\"password\":\"password123\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/auth/internal/login").with(csrf()).contentType("application/json")
                .content("{\"username\":\"gia_huy_mau\",\"password\":\"ChoSinhVien2026!\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/auth/register").with(csrf()).contentType("application/json").content("{}"))
                .andExpect(status().isNotFound());
    }

    @BeforeEach void setup() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        try (var c = DatabaseConnection.getConnection(); var s = c.createStatement()) {
            s.executeUpdate("DELETE FROM login_attempt");
        }
    }

    private OidcIdToken token(String email, String domain, boolean verified) {
        return OidcIdToken.withTokenValue("fixture").subject("subject-" + email)
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(600))
                .claim("email", email).claim("hd", domain).claim("email_verified", verified).build();
    }

    @Test void domainAndMode() throws Exception {
        assertThrows(SecurityException.class, () -> google.begin(request, token("a@vku.udn.vn", "other.vn", true)));
        assertThrows(SecurityException.class, () -> google.begin(request, token("a@vku.udn.vn", "vku.udn.vn", false)));
        assertThrows(IllegalArgumentException.class, () -> google.begin(request, token("a@gmail.com", "vku.udn.vn", true)));
        assertEquals(AuthService.LoginResult.SUCCESS, auth.login(request, "gia_huy_mau", "ChoSinhVien2026!").result());
        assertEquals(AuthService.LoginResult.SUCCESS, auth.login(request, "quan_tri_mau", "ChoSinhVien2026!").result());
        mvc.perform(get("/oauth2/authorization/google")).andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("https://accounts.google.com/o/oauth2/v2/auth?")));
        mvc.perform(get("/register")).andExpect(status().is3xxRedirection()).andExpect(header().string("Location", "/login"));
    }

    @Test void linkRequiresPassword() throws Exception {
        var id = GoogleAccountTest.createLegacyStudent("oldname", "old@vku.udn.vn", "Testing123!");
        var token = token("old@vku.udn.vn","vku.udn.vn",true);
        assertEquals("/login", google.begin(request, token));
        assertEquals(AuthService.LoginResult.INVALID_CREDENTIALS, google.link(request, "wrong").result());
        assertTrue(google.pending(request).needsPassword());
        var session = (MockHttpSession) request.getSession();
        mvc.perform(get("/login").session(session))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("google/link")));
        mvc.perform(post("/api/auth/google/link").session(session).with(csrf())
                .contentType("application/json").content("{\"password\":\"Testing123!\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nextPage").value("/student-profile"));
        assertFalse(auth.isLoggedIn(request));
        assertEquals(id, google.pending(request).existingId());
        assertEquals("/student-profile", google.begin(request, token));
    }

    @Test void onboardingAndRename() throws Exception {
        String email = "first@vku.udn.vn";
        var token = token(email, "vku.udn.vn", true);
        assertEquals("/student-profile", google.begin(request, token));
        assertFalse(auth.isLoggedIn(request));
        var session = (MockHttpSession) request.getSession();
        mvc.perform(get("/student-profile").session(session)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Khoa Kinh tế số")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Hoàn tất đăng ký")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(email)))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("name=\"bio\""))));
        mvc.perform(post("/account/google/switch").session(session).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.containsString("prompt=select_account")));
        mvc.perform(get("/api/students/me").session(session)).andExpect(status().isUnauthorized());
        String profile = """
                {"fullName":"Mai Anh","gender":"FEMALE","dob":"01/01/2003","studentCode":"VKU001",
                 "faculty":"Khoa Kinh tế số","major":"Kinh tế","phone":"0900000012"}
                """;
        for (String invalid : new String[]{profile.replace("Khoa Kinh tế số","abc"), profile.replace("VKU001","MAU0000001")}) {
            mvc.perform(put("/api/students/google/profile").session(session).with(csrf())
                    .contentType("application/json").content(invalid)).andExpect(status().isBadRequest());
            assertTrue(users.findByEmail(email).isEmpty());
        }
        mvc.perform(put("/api/students/google/profile").session(session).with(csrf())
                .contentType("application/json").content(profile)).andExpect(status().isOk())
                .andExpect(jsonPath("$.nextPage").value("/index"));
        assertTrue(auth.hasCompletedProfile(request));
        assertEquals("first", users.findByEmail(email).orElseThrow().getUsername());
        mvc.perform(get("/student-profile").session(session)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("data-rename"))));
        mvc.perform(get("/account/settings").session(session)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-rename")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("google-linked")));
        mvc.perform(put("/api/students/me/username").session(session).with(csrf()).contentType("application/json")
                .content("{\"username\":\"gia_huy_mau\"}")).andExpect(status().isBadRequest());
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var gate = new CyclicBarrier(2);
            Callable<Integer> change = () -> {
                gate.await();
                return mvc.perform(put("/api/students/me/username").session(session).with(csrf())
                        .contentType("application/json").content("{\"username\":\"name" + Thread.currentThread().threadId() + "\"}"))
                        .andReturn().getResponse().getStatus();
            };
            var one = pool.submit(change);
            var two = pool.submit(change);
            assertEquals(java.util.Set.of(200,409), java.util.Set.of(one.get(), two.get()));
        }
        try (var c = DatabaseConnection.getConnection(); var s = c.createStatement()) {
            s.executeUpdate("UPDATE app_user SET username_changed_at=NOW()-INTERVAL '30 DAY' WHERE email='first@vku.udn.vn'");
        }
        mvc.perform(put("/api/students/me/username").session(session).with(csrf()).contentType("application/json")
                .content("{\"username\":\"another\"}")).andExpect(status().isOk());
        assertEquals("/index", google.begin(request, token));
        assertEquals("another", auth.getHeaderAccount(request).orElseThrow().username());
    }
}
