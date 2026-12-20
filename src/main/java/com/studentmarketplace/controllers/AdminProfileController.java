package com.studentmarketplace.controllers;

import java.sql.SQLException;
import java.time.LocalDate;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.ModelAndView;

import com.studentmarketplace.services.AdminService;
import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.utilities.DateUtil;
import com.studentmarketplace.utilities.ValidationUtil;

@RestController
public class AdminProfileController {
    public record ProfileInput(String fullName, String gender, String dob, String adminCode, String department,
                               String phone) {}

    public record ProfileView(String userId, AdminService.MyProfile profile) {}

    public record ProfileResult(String message, String nextPage) {}

    private final AdminService adminService;
    private final AuthService authService;

    public AdminProfileController(AdminService adminService, AuthService authService) {
        this.adminService = adminService;
        this.authService = authService;
    }

    @GetMapping(path = {"/admin-profile", "/views/admin-profile", "/views/admin-profile/",
            "/views/admin-profile/index.html"}, produces = MediaType.TEXT_HTML_VALUE)
    public ModelAndView showPage(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        boolean allowed = authService.isAdmin(request);
        response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
        return new ModelAndView(allowed ? "admin/profile" : "redirect:/access-denied");
    }

    @GetMapping("/moderator/profile")
    public ModelAndView moderatorProfile(HttpServletRequest request) throws SQLException {
        return new ModelAndView(authService.isModerator(request) ? "admin/profile" : "redirect:/access-denied");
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

        boolean wasComplete = authService.hasCompletedProfile(request);
        boolean updated = adminService.updateProfile(userId, input.fullName().strip(), input.gender(), dob,
                input.adminCode().strip(), input.department().strip(), input.phone(), request, authService);
        String nextPage = updated && !wasComplete && authService.hasCompletedProfile(request) ? (authService.isModerator(request) ? "/moderator" : "/admin") : null;
        return new ProfileResult(updated ? "Đã lưu hồ sơ nhân sự." : "Hồ sơ nhân sự không có thay đổi.", nextPage);
    }
}
