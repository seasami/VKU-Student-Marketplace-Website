package com.studentmarketplace.services;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;
import com.studentmarketplace.models.User;
import com.studentmarketplace.repositories.AdminRepository;
import com.studentmarketplace.repositories.DatabaseConnection;
import com.studentmarketplace.repositories.StudentRepository;
import com.studentmarketplace.repositories.UserRepository;
import com.studentmarketplace.utilities.PasswordUtil;
import com.studentmarketplace.utilities.ValidationUtil;

public class UserService {
    private static final int DUPLICATE_KEY_ERROR = 1062;
    private static final int REFERENCED_ROW_ERROR = 1451;

    private static final String student = "STUDENT";
    private static final String admin = "ADMIN";

    private static final String active = "ACTIVE";
    private static final String locked = "LOCKED";
    private static final String disabled = "DISABLED";

    public enum UpdateStatusResult {
        UPDATED,
        UNCHANGED,
        NOT_FOUND
    }

    private final UserRepository repository;
    private final AdminRepository adminRepository = new AdminRepository();
    private final StudentRepository studentRepository = new StudentRepository();

    public UserService() {
        this.repository = new UserRepository();
    }


    public Optional<User> findById(Long userId, HttpServletRequest request, AuthService authService)
            throws SQLException {
        authService.requireAdmin(request, "tra cứu tài khoản");
        return repository.findById(userId);
    }

    public Optional<User> findByUsername(String username, HttpServletRequest request, AuthService authService)
            throws SQLException {
        authService.requireAdmin(request, "tra cứu tài khoản");
        return repository.findByUsername(username);
    }

    public Long createAccount(String username, String email, String password, String role,
                              HttpServletRequest request, AuthService authService) throws SQLException {
        authService.requireAdmin(request, "tạo tài khoản qua chức năng quản trị");
        return createAccount(username, email, password, role);
    }

    Long createStudentAccount(String username, String email, String password) throws SQLException {
        return createAccount(username, email, password, student);
    }

    private Long createAccount(String username, String email, String password, String role) throws SQLException {
        ValidationUtil.requireText(username, "Tên người dùng", 100);
        ValidationUtil.requireEmail(email);
        ValidationUtil.requirePassword(password);
        if (!student.equals(role) && !admin.equals(role)) {
            throw new IllegalArgumentException("Vai trò không hợp lệ.");
        }
        if (repository.findByUsername(username).isPresent()) {
            throw new IllegalArgumentException("Tên người dùng đã tồn tại.");
        }
        if (repository.findByEmail(email).isPresent()) {
            throw new IllegalArgumentException("Email đã tồn tại.");
        }

        User user = new User(username, email, password, role);
        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Long userId = insertAccount(connection, user);
                createDefaultProfile(connection, userId, role);
                connection.commit();
                return userId;
            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }
                throw exception;
            }
        }
    }

    private Long insertAccount(Connection connection, User user) throws SQLException {
        try {
            return repository.insert(connection, user);
        } catch (SQLException exception) {
            if (exception.getErrorCode() == DUPLICATE_KEY_ERROR) {
                if (repository.findByUsername(user.getUsername()).isPresent()) {
                    throw new IllegalArgumentException("Tên người dùng đã tồn tại.", exception);
                }
                if (repository.findByEmail(user.getEmail()).isPresent()) {
                    throw new IllegalArgumentException("Email đã tồn tại.", exception);
                }
            }
            throw exception;
        }
    }

    private void createDefaultProfile(Connection connection, Long userId, String role) throws SQLException {
        boolean isStudent = student.equals(role);
        String profileType = isStudent ? "sinh viên" : "quản trị viên";
        boolean created;
        try {
            created = isStudent
                    ? studentRepository.createDefaultProfile(connection, userId)
                    : adminRepository.createDefaultProfile(connection, userId);
        } catch (SQLException exception) {
            throw new SQLException("Không thể tạo hồ sơ " + profileType + " mặc định khi tạo tài khoản.",
                    exception.getSQLState(), exception.getErrorCode(), exception);
        }
        if (!created) {
            throw new SQLException("Không tìm thấy tài khoản " + profileType + " vừa tạo để khởi tạo hồ sơ.");
        }
    }

    public boolean updateProfile(Long userId, String username, String email,
                                 HttpServletRequest request, AuthService authService) throws SQLException {
        User owner = authService.requireAccountOwner(request, userId);
        if ("STUDENT".equals(owner.getRole())) {
            if (!owner.getEmail().equals(email)) throw new IllegalArgumentException("Không thể đổi email sinh viên.");
            ValidationUtil.requireText(username, "Tên người dùng", 100);
            return !new StudentService().username(owner, username.strip()).value().equals(owner.getUsername());
        }
        ValidationUtil.requireEmail(email);

        Optional<User> existingUser = repository.findById(userId);
        if (existingUser.isEmpty()) {
            return false;
        }
        User user = existingUser.get();
        if (username.equals(user.getUsername()) && email.equals(user.getEmail())) {
            return false;
        }
        if (repository.findByUsername(username)
                .filter(existing -> !userId.equals(existing.getUserId())).isPresent()) {
            throw new IllegalArgumentException("Tên người dùng đã tồn tại.");
        }
        if (repository.findByEmail(email)
                .filter(existing -> !userId.equals(existing.getUserId())).isPresent()) {
            throw new IllegalArgumentException("Email đã tồn tại.");
        }
        try {
            return repository.update(userId, username, email) > 0;
        } catch (SQLException exception) {
            if (exception.getErrorCode() == DUPLICATE_KEY_ERROR) {
                throw new IllegalArgumentException("Tên người dùng hoặc email đã tồn tại.", exception);
            }
            throw exception;
        }
    }

    boolean updatePasswordIfUnchanged(User user, String password) throws SQLException {
        String currentPasswordHash = user.getPasswordHash();
        if (PasswordUtil.verifyPassword(password, currentPasswordHash)) {
            throw new IllegalArgumentException("Mật khẩu mới phải khác mật khẩu hiện tại.");
        }

        String newPasswordHash = PasswordUtil.hashPassword(password);
        return repository.updatePasswordIfUnchanged(user.getUserId(), currentPasswordHash, newPasswordHash) == 1;
    }

    public UpdateStatusResult updateStatus(Long userId, String status,
                                           HttpServletRequest request, AuthService authService) throws SQLException {
        authService.requireAdmin(request, "đổi trạng thái tài khoản");
        if (!active.equals(status) && !locked.equals(status) && !disabled.equals(status)) {
            throw new IllegalArgumentException("Trạng thái tài khoản không hợp lệ.");
        }
        
        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Optional<String> currentStatus = repository.findStatusForUpdate(connection, userId);
                UpdateStatusResult result;
                if (currentStatus.isEmpty()) {
                    result = UpdateStatusResult.NOT_FOUND;
                } else if (status.equals(currentStatus.get())) {
                    result = UpdateStatusResult.UNCHANGED;
                } else {
                    if (repository.updateStatus(connection, userId, status) != 1) {
                        throw new SQLException("Không thể cập nhật trạng thái tài khoản.");
                    }
                    result = UpdateStatusResult.UPDATED;
                }
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }
                throw exception;
            }
        }
    }

    public boolean delete(Long userId, HttpServletRequest request, AuthService authService) throws SQLException {
        authService.requireAdmin(request, "xóa tài khoản");
        try {
            if (repository.delete(userId) == 1) {
                return true;
            }
        } catch (SQLException exception) {
            if (exception.getErrorCode() == REFERENCED_ROW_ERROR) {
                throw new IllegalStateException("Không thể xóa tài khoản vì tài khoản còn dữ liệu liên kết.", exception);
            }
            throw exception;
        }
        requireDisabledAccount(repository, userId, "xóa tài khoản");
        throw new IllegalStateException("Trạng thái tài khoản đã thay đổi trong khi xóa. Vui lòng thử lại.");
    }

    static void requireDisabledAccount(UserRepository repository, Long userId, String action) throws SQLException {
        String status = repository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản cần xóa theo ID " + userId + "."))
                .getStatus();
        if (active.equals(status)) {
            throw new IllegalStateException("Không thể " + action
                    + " vì tài khoản đích đang hoạt động (ACTIVE). Hãy chuyển tài khoản sang DISABLED trước.");
        }
        if (locked.equals(status)) {
            throw new IllegalStateException("Không thể " + action
                    + " vì tài khoản đích đang bị khóa (LOCKED). Hãy chuyển tài khoản sang DISABLED trước.");
        }
        if (!disabled.equals(status)) {
            throw new IllegalStateException("Chỉ được " + action + " khi tài khoản đích ở trạng thái DISABLED.");
        }
    }
}