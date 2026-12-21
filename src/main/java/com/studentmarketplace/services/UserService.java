package com.studentmarketplace.services;

import java.sql.Connection;
import java.sql.SQLException;
import static com.studentmarketplace.repositories.AdminRepositorySql.audit;
import static com.studentmarketplace.utilities.JdbcUtil.inTransaction;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;
import com.studentmarketplace.models.User;
import com.studentmarketplace.repositories.AdminRepository;
import com.studentmarketplace.repositories.ModeratorRepository;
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

    private final UserRepository repository;
    private final AdminRepository adminRepository = new AdminRepository();
    private final ModeratorRepository moderatorRepository = new ModeratorRepository();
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
        Long actor = authService.requireAdmin(request, "tạo tài khoản qua chức năng quản trị");
        return createAccount(username, email, password, role, actor);
    }

    Long createStudentAccount(String username, String email, String password) throws SQLException {
        return createAccount(username, email, password, student, null);
    }

    private Long createAccount(String username, String email, String password, String role, Long actor) throws SQLException {
        ValidationUtil.requireText(username, "Tên người dùng", 100);
        ValidationUtil.requireEmail(email);
        ValidationUtil.requirePassword(password);
        if (!student.equals(role) && !admin.equals(role) && !"MODERATOR".equals(role)) {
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
                if (actor != null) audit(connection,actor,"ACCOUNT_CREATE",userId,username + " · " + role);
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
            case "STUDENT" -> "sinh viên";
            case "MODERATOR" -> "kiểm duyệt viên";
            case "ADMIN" -> "quản trị viên";
            default -> throw new IllegalArgumentException("Vai trò không hợp lệ.");
        };
        boolean created;
        try {
            created = switch (role) {
                case "STUDENT" -> studentRepository.createDefaultProfile(connection, userId);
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