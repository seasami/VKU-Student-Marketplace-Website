package com.studentmarketplace.services;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;
import com.studentmarketplace.models.Admin;
import com.studentmarketplace.models.User;
import com.studentmarketplace.repositories.AdminRepository;
import com.studentmarketplace.repositories.UserRepository;
import com.studentmarketplace.utilities.ValidationUtil;

public class AdminProfileService {
    public record MyProfile(Long userId, String username, String email, String fullName, String gender,
                            LocalDate dob, String adminCode, String department, String phone) {
    }

    private final AdminRepository repository;
    private final UserRepository userRepository;

    public AdminProfileService() {
        this.repository = new AdminRepository();
        this.userRepository = new UserRepository();
    }

    public Optional<MyProfile> getMyProfile(HttpServletRequest request, AuthService authService) throws SQLException {
        User account = authService.requireActiveAccount(request);
        requireAdminRole(account);
        return repository.findById(account.getUserId())
                .map(profile -> new MyProfile(profile.getUserId(), profile.getUsername(), profile.getEmail(),
                        profile.getFullName(), profile.getGender(), profile.getDob(), profile.getAdminCode(),
                        profile.getDepartment(), profile.getPhone()));
    }

    private static void requireAdminRole(User account) {
        if (!"ADMIN".equals(account.getRole())) {
            throw new SecurityException("Chỉ tài khoản quản trị viên mới có hồ sơ quản trị viên.");
        }
    }

    public boolean updateProfile(Long userId, String fullName, String gender, LocalDate dob, String adminCode,
                                 String department, String phone, HttpServletRequest request, AuthService authService)
            throws SQLException {
        User account = authService.requireAccountOwner(request, userId);
        requireAdminRole(account);

        if (dob != null) {
            ValidationUtil.requireAge(dob);
        }

        adminCode = adminCode == null || adminCode.isBlank() ? null : adminCode;
        phone = phone == null || phone.isBlank() ? null : phone;
        if (adminCode != null && repository.search(null, adminCode, null, null, null).stream()
                .anyMatch(a -> !a.getUserId().equals(userId))) {
            throw new IllegalArgumentException("Mã quản trị viên đã tồn tại.");
        }
        if (phone != null && repository.search(null, null, null, phone, null).stream()
                .anyMatch(a -> !a.getUserId().equals(userId))) {
            throw new IllegalArgumentException("Số điện thoại đã tồn tại.");
        }

        Admin admin = new Admin(userId, null, null, null, "ADMIN", null, null, null,
                fullName, gender, dob, adminCode, department, phone);
        if (repository.findById(userId).isEmpty()) {
            return repository.createAdmin(admin);
        }
        return repository.update(admin) > 0;
    }
}