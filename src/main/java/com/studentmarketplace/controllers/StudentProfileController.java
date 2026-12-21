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

import com.studentmarketplace.models.Student;
import com.studentmarketplace.services.GoogleAccountService;
import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.services.StudentService;
import com.studentmarketplace.utilities.DateUtil;
import com.studentmarketplace.utilities.ValidationUtil;

@RestController
public class StudentProfileController {
    public record ProfileInput(String fullName, String gender, String dob, String studentCode, String faculty,
                               String major, String phone, String bio, String newPassword, String confirmPassword) {}

    public record ProfileView(String userId, StudentService.MyProfile profile) {}

    public record ProfileResult(String message, String nextPage) {}

    private final StudentService studentService;
    private final AuthService authService;

    private final GoogleAccountService google;

    public StudentProfileController(StudentService studentService, AuthService authService, GoogleAccountService google) {
        this.google = google;
        this.studentService = studentService;
        this.authService = authService;
    }

    @GetMapping(path = {"/student-profile", "/views/student-profile", "/views/student-profile/",
            "/views/student-profile/index.html"}, produces = MediaType.TEXT_HTML_VALUE)
    public ModelAndView showPage(HttpServletRequest request, HttpServletResponse response) throws SQLException {
        var pending = google.pending(request);
        boolean onboarding = pending != null && !pending.needsPassword();
        boolean allowed = onboarding || authService.isStudent(request);
        response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
        return new ModelAndView(allowed ? "profile/student" : "redirect:/access-denied")
                .addObject("faculties", StudentService.FACULTIES)
                .addObject("offerPassword", onboarding && pending.existingId() == null && authService.mode.localStudents())
                .addObject("pendingEmail", onboarding ? pending.email() : null);
    }

    @GetMapping("/student-profile/{tab:selling|reviews}")
    public ModelAndView sellerProfile(@PathVariable("tab") String tab, HttpServletRequest request) throws SQLException {
        if (!authService.isStudent(request)) return new ModelAndView("redirect:/access-denied");
        return new ModelAndView("listings/seller")
                .addObject("profileTab", tab)
                .addObject("sellerId", authService.getCurrentUserId(request));
    }

    @GetMapping(path = "/api/students/me", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ProfileView> getMyProfile(HttpServletRequest request) throws SQLException {
        StudentService.MyProfile profile = studentService.getMyProfile(request, authService).orElse(null);
        Long userId = profile == null ? authService.getCurrentUserId(request) : profile.userId();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new ProfileView(userId.toString(), profile));
    }

    public record Rename(String username) {}

    @GetMapping("/api/students/me/username")
    public StudentService.Username username(HttpServletRequest request) throws SQLException {
        return studentService.username(request, authService, null);
    }

    @PutMapping("/api/students/me/username")
    public StudentService.Username rename(HttpServletRequest request, @RequestBody Rename input) throws SQLException {
        if (input.username() == null || input.username().isBlank()) throw new IllegalArgumentException("Hãy nhập tên người dùng.");
        ValidationUtil.requireText(input.username(), "Tên người dùng", 100);
        return studentService.username(request, authService, input.username().strip());
    }

    @PutMapping(path = "/api/students/{id}/profile", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ProfileResult updateProfile(@PathVariable("id") String id, @RequestBody ProfileInput input,
                                       HttpServletRequest request) throws SQLException {
        boolean onboarding = "google".equals(id);
        Long userId = onboarding ? null : ValidationUtil.parseId(id);
        ValidationUtil.requireText(input.fullName(), "Họ tên", 160);
        ValidationUtil.requireText(input.gender(), "Giới tính", 6);
        ValidationUtil.oneOf(input.gender(), "Giới tính", "MALE", "FEMALE", "OTHER");
        LocalDate dob = DateUtil.parseRequiredDate(input.dob(), "Ngày sinh");
        ValidationUtil.requireText(input.studentCode(), "Mã sinh viên", 10);
        ValidationUtil.requireText(input.faculty(), "Khoa", 120);
        if (!StudentService.FACULTIES.contains(input.faculty())) throw new IllegalArgumentException("Khoa không hợp lệ.");
        ValidationUtil.requireText(input.major(), "Ngành học", 120);
        ValidationUtil.requireText(input.phone(), "Số điện thoại", 10);
        ValidationUtil.requirePhoneNumber(input.phone());
        String bio = ValidationUtil.normalizeBio(input.bio());

        if (onboarding) {
            ValidationUtil.requireAge(dob);
            if (!java.util.Objects.equals(input.newPassword(), input.confirmPassword())) {
                throw new IllegalArgumentException("Xác nhận mật khẩu không khớp.");
            }
            google.finish(request, input.newPassword(), accountId -> new Student(accountId, null, null, null, "STUDENT", "ACTIVE", null, null,
                    input.fullName().strip(), input.gender(), dob, input.studentCode().strip(), input.faculty(),
                    input.major().strip(), input.phone(), bio));
            return new ProfileResult("Đã hoàn thiện hồ sơ.", "/index");
        }
        boolean wasComplete = authService.hasCompletedProfile(request);
        boolean updated = studentService.updateProfile(userId, input.fullName().strip(), input.gender(), dob,
                input.studentCode().strip(), input.faculty().strip(), input.major().strip(), input.phone(), bio,
                request, authService);
        String nextPage = updated && !wasComplete && authService.hasCompletedProfile(request) ? "/marketplace" : null;
        return new ProfileResult(updated ? "Đã lưu hồ sơ sinh viên." : "Hồ sơ sinh viên không có thay đổi.", nextPage);
    }
}
