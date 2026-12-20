package com.studentmarketplace.services;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;
import com.studentmarketplace.models.Admin;
import com.studentmarketplace.models.User;
import com.studentmarketplace.repositories.AdminRepository;
import com.studentmarketplace.repositories.UserRepository;
import com.studentmarketplace.utilities.ValidationUtil;

public class AdminService {
    private static final int DUPLICATE_KEY_ERROR = 1062;

    public record MyProfile(Long userId, String username, String email, String fullName, String gender,
                            LocalDate dob, String adminCode, String department, String phone) {
    }

    private final AdminRepository repository;
    private final UserRepository userRepository;

    public AdminService() {
        this.repository = new AdminRepository();
        this.userRepository = new UserRepository();
    }

    public Optional<Admin> findById(Long adminId, HttpServletRequest request, AuthService authService)
            throws SQLException {
        authService.requireAdmin(request, "xem thông tin quản trị viên");
        return repository.findById(adminId);
    }

    public Optional<Admin> findByUsername(String username, HttpServletRequest request, AuthService authService)
            throws SQLException {
        authService.requireAdmin(request, "xem thông tin quản trị viên");
        return repository.findByUsername(username);
    }

    public List<Admin> search(String fullName, String adminCode, String gender, String phone, String department,
                              HttpServletRequest request, AuthService authService) throws SQLException {
        authService.requireAdmin(request, "tìm kiếm quản trị viên");
        return repository.search(fullName, adminCode, gender, phone, department);
    }

    public Optional<MyProfile> getMyProfile(HttpServletRequest request, AuthService authService) throws SQLException {
        User account = authService.requireActiveAccount(request);
        requireStaffRole(account);
        return repository.findById(account.getUserId())
                .map(profile -> new MyProfile(profile.getUserId(), profile.getUsername(), profile.getEmail(),
                        profile.getFullName(), profile.getGender(), profile.getDob(), profile.getAdminCode(),
                        profile.getDepartment(), profile.getPhone()));
    }

    private static void requireStaffRole(User account) {
        if (!"ADMIN".equals(account.getRole()) && !"MODERATOR".equals(account.getRole())) {
            throw new SecurityException("Chỉ tài khoản quản trị viên mới có hồ sơ quản trị viên.");
        }
    }

    public boolean createProfile(Long userId, String fullName, String gender, LocalDate dob, String adminCode,
                                 String department, String phone, HttpServletRequest request, AuthService authService)
            throws SQLException {
        authService.requireAdmin(request, "tạo hồ sơ quản trị viên");
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Người dùng không tồn tại."));
        if (!"ADMIN".equalsIgnoreCase(user.getRole())) {
            throw new IllegalArgumentException("Tài khoản không có quyền thực hiện chức năng này.");
        }

        if (repository.search(null, adminCode, null, null, null).size() > 0) {
            throw new IllegalArgumentException("Mã quản trị viên đã tồn tại.");
        } else if (repository.search(null, null, null, phone, null).size() > 0) {
            throw new IllegalArgumentException("Số điện thoại đã tồn tại.");
        }

        ValidationUtil.requireAge(dob);

        Admin admin = new Admin(userId, null, null, null, "ADMIN", null, null, null,
                fullName, gender, dob, adminCode, department, phone);
        try {
            return repository.createAdmin(admin);
        } catch (SQLException exception) {
            if (exception.getErrorCode() == DUPLICATE_KEY_ERROR) {
                throw new IllegalArgumentException("Hồ sơ quản trị viên đã tồn tại.", exception);
            }
            throw exception;
        }
    }

    public boolean updateProfile(Long userId, String fullName, String gender, LocalDate dob, String adminCode,
                                 String department, String phone, HttpServletRequest request, AuthService authService)
            throws SQLException {
        User account = authService.requireAccountOwner(request, userId);
        requireStaffRole(account);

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

    public boolean deleteProfile(Long userId, HttpServletRequest request, AuthService authService) throws SQLException {
        authService.requireAdmin(request, "xóa hồ sơ quản trị viên");
        if (repository.delete(userId) == 1) {
            return true;
        }
        UserService.requireDisabledAccount(userRepository, userId, "xóa hồ sơ quản trị viên");
        if (repository.findById(userId).isPresent()) {
            throw new IllegalStateException("Trạng thái tài khoản đã thay đổi trong khi xóa hồ sơ. Vui lòng thử lại.");
        }
        throw new IllegalArgumentException("Không tìm thấy hồ sơ quản trị viên với ID " + userId + ".");
    }
}