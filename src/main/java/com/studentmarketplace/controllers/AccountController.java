package com.studentmarketplace.controllers;

import java.sql.SQLException;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.ModelAndView;

import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.services.AvatarService;
import com.studentmarketplace.services.GoogleAccountService;
import com.studentmarketplace.utilities.ValidationUtil;

@RestController
public class AccountController {
    public record PasswordInput(String currentPassword, String newPassword, String confirmPassword) {}

    private final AuthService auth;
    private final AvatarService avatars;

    private final GoogleAccountService google;

    public AccountController(AuthService auth, AvatarService avatars, GoogleAccountService google) {
        this.google = google;
        this.auth = auth;
        this.avatars = avatars;
    }

    @GetMapping(path = "/account/settings", produces = MediaType.TEXT_HTML_VALUE)
    public ModelAndView settings(HttpServletRequest request) throws SQLException {
        var account = auth.getHeaderAccount(request);
        if (account.isEmpty()) return new ModelAndView("redirect:/login");
        boolean student = account.get().student();
        return new ModelAndView("auth/settings")
                .addObject("allowGoogleReset", student && auth.mode.localStudents() && auth.mode.googleEnabled())
                .addObject("showUsername", student && auth.hasCompletedProfile(request))
                .addObject("googleStatus", student ? google.linkStatus(request) : null);
    }

    public record Recovery(String email, String code, String newPassword, String confirmPassword) {}

    @GetMapping("/forgot-password")
    public ModelAndView forgot(HttpServletRequest request) throws SQLException {
        boolean googleReset = request.getParameter("google") != null;
        if (googleReset && !auth.googleVerified(request)) return new ModelAndView("redirect:/account/settings");
        return new ModelAndView("auth/forgot-password").addObject("googleReset", googleReset);
    }

    @PostMapping("/api/account/password/reset-code")
    public ResponseEntity<Void> sendCode(HttpServletRequest request, @RequestBody Recovery input) throws SQLException {
        auth.requestReset(request, input.email());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/account/password/reset")
    public ResponseEntity<Void> reset(HttpServletRequest request, @RequestBody Recovery input) throws SQLException {
        ValidationUtil.requirePassword(input.newPassword());
        if (!input.newPassword().equals(input.confirmPassword())) {
            throw new IllegalArgumentException("Xác nhận mật khẩu mới không khớp.");
        }
        auth.resetPassword(request, input.email(), input.code(), input.newPassword());
        return ResponseEntity.noContent().build();
    }

    @GetMapping(path = "/account/password", produces = MediaType.TEXT_HTML_VALUE)
    public ModelAndView passwordPage(HttpServletRequest request) throws SQLException {
        return new ModelAndView(auth.canChangePassword(request) ? "auth/change-password" : "redirect:/login");
    }

    @PutMapping(path = "/api/account/password", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> changePassword(HttpServletRequest request, @RequestBody PasswordInput input)
            throws SQLException {
        ValidationUtil.requireText(input.currentPassword(), "Mật khẩu hiện tại", 128);
        ValidationUtil.requirePassword(input.newPassword());
        if (!input.newPassword().equals(input.confirmPassword())) {
            throw new IllegalArgumentException("Xác nhận mật khẩu mới không khớp.");
        }
        auth.changePassword(request, input.currentPassword(), input.newPassword());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/account/avatar")
    public ResponseEntity<byte[]> avatar(HttpServletRequest request) throws SQLException {
        return avatars.findMine(request)
                .map(image -> ResponseEntity.ok().contentType(MediaType.IMAGE_PNG)
                        .cacheControl(CacheControl.noStore()).body(image))
                .orElseGet(() -> ResponseEntity.notFound().cacheControl(CacheControl.noStore()).build());
    }

    @PutMapping(path = "/api/account/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> updateAvatar(HttpServletRequest request, @RequestParam("image") MultipartFile file)
            throws SQLException {
        avatars.updateMine(request, file);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/api/account/avatar")
    public ResponseEntity<Void> deleteAvatar(HttpServletRequest request) throws SQLException {
        avatars.deleteMine(request);
        return ResponseEntity.noContent().build();
    }
}
