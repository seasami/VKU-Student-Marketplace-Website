package com.studentmarketplace.controllers;

import java.sql.SQLException;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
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
    public ModelAndView home() {
        return new ModelAndView("redirect:/login");
    }

    @GetMapping(path = {"/login", "/views/login/index.html"}, produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<Resource> showPage() {
        return ResponseEntity.ok().contentType(MediaType.TEXT_HTML)
                .body(new ClassPathResource("views/login/index.html"));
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
            case SUCCESS -> {
                String page = authService.isAdmin(request) ? "admin-profile" : "student-profile";
                yield ResponseEntity.ok(new LoginResult("Đăng nhập thành công.", "/" + page));
            }
        };
    }

    @PostMapping(path = "/api/auth/logout", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        authService.logout(request);
        return ResponseEntity.noContent().build();
    }
}
