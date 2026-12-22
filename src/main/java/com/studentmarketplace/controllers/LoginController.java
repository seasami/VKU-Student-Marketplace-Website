package com.studentmarketplace.controllers;

import java.sql.SQLException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.ModelAndView;

import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.services.GoogleAccountService;
import com.studentmarketplace.utilities.ValidationUtil;

@RestController
public class LoginController {
    public record LoginInput(String username, String password) {}

    public record LoginResult(String message, String nextPage) {}

    private final AuthService authService;

    private final GoogleAccountService google;

    public LoginController(AuthService authService, GoogleAccountService google) {
        this.google = google;
        this.authService = authService;
    }

    @GetMapping("/register")
    public ModelAndView register() {
        return new ModelAndView("redirect:/login");
    }

    @GetMapping(path = {"/login", "/internal/login"}, produces = MediaType.TEXT_HTML_VALUE)
    public ModelAndView showPage(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
        String page = landingPage(request);
        var pending = google.pending(request);
        boolean internal = "/internal/login".equals(request.getAttribute(org.springframework.web.servlet.HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE));
        boolean linking = !internal && pending != null && pending.needsPassword();
        return new ModelAndView("/login".equals(page) ? "auth/login" : "redirect:" + page)
                .addObject("internal", internal)
                .addObject("linkEmail", linking ? pending.email() : null);
    }

    @PostMapping(path = "/api/auth/internal/login", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<LoginResult> login(@RequestBody LoginInput input, HttpServletRequest request)
            throws SQLException {
        String username = input.username() == null ? null : input.username().strip();
        ValidationUtil.requireText(username, "Tên người dùng", 100);
        ValidationUtil.requireText(input.password(), "Mật khẩu", 128);
        return loginResult(request, authService.login(request, username, input.password()), false);
    }

    @PostMapping(path = "/api/auth/google/link", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<LoginResult> link(@RequestBody LoginInput input, HttpServletRequest request)
            throws SQLException {
        ValidationUtil.requireText(input.password(), "Mật khẩu", 128);
        return loginResult(request, google.link(request, input.password()), true);
    }

    private ResponseEntity<LoginResult> loginResult(HttpServletRequest request, AuthService.LoginOutcome outcome,
                                                  boolean linking) throws SQLException {
        if (outcome.retryAfter() > 0) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .header(HttpHeaders.RETRY_AFTER, Long.toString(outcome.retryAfter()))
                    .body(new LoginResult("Quá nhiều lần thử. Vui lòng thử lại sau.", null));
        }
        return switch (outcome.result()) {
            case INVALID_CREDENTIALS -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new LoginResult("Tên người dùng hoặc mật khẩu không đúng.", null));
            case ACCOUNT_INACTIVE -> ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new LoginResult("Tài khoản đang bị khóa hoặc đã bị vô hiệu hóa.", null));
            case SUCCESS -> ResponseEntity.ok(new LoginResult("Đăng nhập thành công.",
                    linking && authService.isLoggedIn(request) ? "/index" : landingPage(request)));
        };
    }

    private String landingPage(HttpServletRequest request) throws SQLException {
        var pending = google.pending(request);
        if (pending != null && !pending.needsPassword()) return "/student-profile";
        var profile = authService.getSessionProfile(request);
        if (profile.isEmpty()) {
            return "/login";
        }
        if ("MODERATOR".equals(profile.get().role())) {
            return profile.get().completed() ? "/moderator" : "/moderator/profile";
        }
        if (profile.get().completed()) {
            return "ADMIN".equals(profile.get().role()) ? "/admin" : "/marketplace";
        }
        return "ADMIN".equals(profile.get().role()) ? "/admin-profile" : "/student-profile";
    }

    @PostMapping(path = "/api/auth/logout", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        authService.logout(request);
        return ResponseEntity.noContent().build();
    }
}
