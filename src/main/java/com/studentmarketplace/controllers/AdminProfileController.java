package com.studentmarketplace.controllers;

import java.net.URI;
import java.sql.SQLException;
import java.time.LocalDate;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.studentmarketplace.services.AdminService;
import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.utilities.DateUtil;
import com.studentmarketplace.utilities.ValidationUtil;

@RestController
public class AdminProfileController {
    public record ProfileInput(String fullName, String gender, String dob, String adminCode, String department,
                               String phone) {}

    public record ProfileView(String userId, AdminService.MyProfile profile) {}

    public record ProfileResult(String message) {}

    private final AdminService adminService;
    private final AuthService authService;

    public AdminProfileController(AdminService adminService, AuthService authService) {
        this.adminService = adminService;
        this.authService = authService;
    }

    @GetMapping(path = {"/admin-profile", "/views/admin-profile", "/views/admin-profile/",
            "/views/admin-profile/index.html"}, produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<Resource> showPage(HttpServletRequest request) throws SQLException {
        if (!authService.isAdmin(request)) {
            return ResponseEntity.status(HttpStatus.FOUND).cacheControl(CacheControl.noStore())
                    .location(URI.create(request.getContextPath() + "/access-denied")).build();
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.TEXT_HTML)
                .body(new ClassPathResource("views/admin-profile/index.html"));
    }

    @GetMapping(path = "/api/admins/me", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ProfileView> getMyProfile(HttpServletRequest request) throws SQLException {
        AdminService.MyProfile profile = adminService.getMyProfile(request, authService).orElse(null);
        Long userId = profile == null ? authService.getCurrentUserId(request) : profile.userId();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new ProfileView(userId.toString(), profile));
    }

    @PutMapping(path = "/api/admins/{id}/profile", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ProfileResult updateProfile(@PathVariable("id") String id, @RequestBody ProfileInput input,
                                       HttpServletRequest request) throws SQLException {
        Long userId = ValidationUtil.parseId(id);
        ValidationUtil.requireText(input.fullName(), "Họ tên", 160);
        ValidationUtil.requireText(input.gender(), "Giới tính", 6);
        ValidationUtil.oneOf(input.gender(), "Giới tính", "MALE", "FEMALE", "OTHER");
        LocalDate dob = DateUtil.parseRequiredDate(input.dob(), "Ngày sinh");
        ValidationUtil.requireText(input.adminCode(), "Mã quản trị viên", 40);
        ValidationUtil.requireText(input.department(), "Phòng ban", 120);
        ValidationUtil.requireText(input.phone(), "Số điện thoại", 10);
        ValidationUtil.requirePhoneNumber(input.phone());

        boolean updated = adminService.updateProfile(userId, input.fullName().strip(), input.gender(), dob,
                input.adminCode().strip(), input.department().strip(), input.phone(), request, authService);
        return new ProfileResult(updated ? "Đã lưu hồ sơ quản trị viên." : "Hồ sơ quản trị viên không có thay đổi.");
    }
}
