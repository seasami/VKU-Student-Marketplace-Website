package com.studentmarketplace.controllers;

import java.sql.SQLException;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.ModelAndView;

import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.utilities.ValidationUtil;

@RestController
public class RegisterController {
    public record RegisterInput(String username, String email, String password, String code) {}

    public record CodeInput(String email) {}

    public record CodeResult(String message) {}

    public record RegistrationOptions(boolean emailVerificationRequired) {}

    public record RegisterResult(String userId, String message) {}

    private final AuthService authService;

    public RegisterController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping(path = {"/register", "/views/register/index.html"}, produces = MediaType.TEXT_HTML_VALUE)
    public ModelAndView showPage() {
        return new ModelAndView("auth/register")
                .addObject("localStudents", authService.mode.localStudents())
                .addObject("googleEnabled", authService.mode.googleEnabled());
    }

    @GetMapping(path = "/api/auth/register/options", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RegistrationOptions> options() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new RegistrationOptions(authService.isRegistrationVerificationEnabled()));
    }

    @PostMapping(path = "/api/auth/register/code", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public CodeResult sendCode(@RequestBody CodeInput input, HttpServletRequest request) {
        authService.sendRegistrationCode(request, input.email());
        return new CodeResult("Đã gửi mã xác nhận đến email VKU. Mã có hiệu lực trong 10 phút.");
    }

    @PostMapping(path = "/api/auth/register", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterResult register(@RequestBody RegisterInput input, HttpServletRequest request) throws SQLException {
        String username = input.username() == null ? null : input.username().strip();
        ValidationUtil.requireText(username, "Tên người dùng", 100);
        ValidationUtil.requirePassword(input.password());

        Long userId = authService.register(request, username, input.email(), input.password(), input.code());
        return new RegisterResult(userId.toString(), "Đăng ký thành công.");
    }
}
