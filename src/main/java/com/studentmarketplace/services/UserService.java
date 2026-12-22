package com.studentmarketplace.services;

import java.sql.Connection;
import java.sql.SQLException;
import static com.studentmarketplace.repositories.AdminRepositorySql.audit;
import static com.studentmarketplace.utilities.JdbcUtil.inTransaction;

import jakarta.servlet.http.HttpServletRequest;
import com.studentmarketplace.models.User;
import com.studentmarketplace.repositories.AdminRepository;
import com.studentmarketplace.repositories.ModeratorRepository;
import com.studentmarketplace.repositories.DatabaseConnection;
import com.studentmarketplace.repositories.UserRepository;
import com.studentmarketplace.utilities.PasswordUtil;
import com.studentmarketplace.utilities.ValidationUtil;

public class UserService {
    private static final int DUPLICATE_KEY_ERROR = 1062;
    private static final int REFERENCED_ROW_ERROR = 1451;

    private static final String admin = "ADMIN";

    private static final String active = "ACTIVE";
    private static final String locked = "LOCKED";
    private static final String disabled = "DISABLED";

    private final UserRepository repository;
    private final AdminRepository adminRepository = new AdminRepository();
    private final ModeratorRepository moderatorRepository = new ModeratorRepository();

    public UserService() {
        this.repository = new UserRepository();
    }

    public Long createAccount(String username, String email, String password, String role,
                              HttpServletRequest request, AuthService authService) throws SQLException {
        Long actor = authService.requireAdmin(request, "tạo tài khoản qua chức năng quản trị");
        ValidationUtil.requireText(username, "Tên người dùng", 100);
        ValidationUtil.requireEmail(email);
        ValidationUtil.requirePassword(password);
        if (!admin.equals(role) && !"MODERATOR".equals(role)) {
            throw new IllegalArgumentException("Chỉ cấp tài khoản nội bộ.");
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
                audit(connection,actor,"ACCOUNT_CREATE",userId,username + " · " + role);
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
        String profileType = switch (role) {
            case "MODERATOR" -> "kiểm duyệt viên";
            case "ADMIN" -> "quản trị viên";
            default -> throw new IllegalArgumentException("Vai trò không hợp lệ.");
        };
        boolean created;
        try {
            created = switch (role) {
                case "MODERATOR" -> moderatorRepository.createDefaultProfile(connection, userId);
                case "ADMIN" -> adminRepository.createDefaultProfile(connection, userId);
                default -> throw new IllegalArgumentException("Vai trò không hợp lệ.");
            };
        } catch (SQLException exception) {
            throw new SQLException("Không thể tạo hồ sơ " + profileType + " mặc định khi tạo tài khoản.",
                    exception.getSQLState(), exception.getErrorCode(), exception);
        }
        if (!created) {
            throw new SQLException("Không tìm thấy tài khoản " + profileType + " vừa tạo để khởi tạo hồ sơ.");
        }
    }

    boolean updatePasswordIfUnchanged(User user, String password) throws SQLException {
        String currentPasswordHash = user.getPasswordHash();
        if (PasswordUtil.verifyPassword(password, currentPasswordHash)) {
            throw new IllegalArgumentException("Mật khẩu mới phải khác mật khẩu hiện tại.");
        }

        String newPasswordHash = PasswordUtil.hashPassword(password);
        if (repository.updatePasswordIfUnchanged(user.getUserId(), currentPasswordHash, newPasswordHash) != 1) return false;
        user.setPasswordHash(newPasswordHash);
        return true;
    }

    public boolean delete(Long userId, HttpServletRequest request, AuthService authService) throws SQLException {
        Long actor = authService.requireAdmin(request, "xóa tài khoản");
        try {
            if (inTransaction(c -> {
                if (repository.delete(c,userId) != 1) return false;
                audit(c,actor,"ACCOUNT_DELETE",userId,"Đã xóa tài khoản vô hiệu hóa");
                return true;
            })) {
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