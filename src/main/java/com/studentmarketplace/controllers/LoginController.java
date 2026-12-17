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
import com.studentmarketplace.utilities.ValidationUtil;

@RestController
public class LoginController {
    public record LoginInput(String username, String password) {}

    public record LoginResult(String message, String nextPage) {}

    private final AuthService authService;

    public LoginController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/")
    public ModelAndView home(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
        return new ModelAndView("redirect:" + landingPage(request));
    }

    @GetMapping(path = {"/login", "/views/login/index.html"}, produces = MediaType.TEXT_HTML_VALUE)
    public ModelAndView showPage(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
        String page = landingPage(request);
        return new ModelAndView("/login".equals(page) ? "auth/login" : "redirect:" + page);
    }

    @PostMapping(path = "/api/auth/login", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<LoginResult> login(@RequestBody LoginInput input, HttpServletRequest request)
            throws SQLException {
        String username = input.username() == null ? null : input.username().strip();
        ValidationUtil.requireText(username, "Tên người dùng", 100);
        ValidationUtil.requireText(input.password(), "Mật khẩu", 128);

        return switch (authService.login(request, username, input.password())) {
            case INVALID_CREDENTIALS -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new LoginResult("Tên người dùng hoặc mật khẩu không đúng.", null));
            case ACCOUNT_INACTIVE -> ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new LoginResult("Tài khoản đang bị khóa hoặc đã bị vô hiệu hóa.", null));
            case SUCCESS -> ResponseEntity.ok(new LoginResult("Đăng nhập thành công.", landingPage(request)));
        };
    }

    private String landingPage(HttpServletRequest request) throws SQLException {
        var profile = authService.getSessionProfile(request);
        if (profile.isEmpty()) {
            return "/login";
        }
        if (profile.get().completed()) {
            return "/marketplace";
        }
        return "ADMIN".equals(profile.get().role()) ? "/admin-profile" : "/student-profile";
    }

    @PostMapping(path = "/api/auth/logout", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        authService.logout(request);
        return ResponseEntity.noContent().build();
    }
}
