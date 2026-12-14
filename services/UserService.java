package services;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

import models.User;
import repositories.DatabaseConnection;
import repositories.UserRepository;
import utilities.PasswordUtil;
import utilities.ValidationUtil;

public class UserService {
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

    public UserService() {
        this.repository = new UserRepository();
    }


    public Optional<User> findById(Long userId) throws SQLException {
        ValidationUtil.requireId(userId);
        Optional<User> user = repository.findById(userId);
        if (user.isEmpty()) {
            return Optional.empty();
        }
        return user;
    }

    public Optional<User> findByUsername(String username) throws SQLException {
        ValidationUtil.requireText(username, "Tên người dùng", 100);
        Optional<User> user = repository.findByUsername(username);
        if (user.isEmpty()) {
            return Optional.empty();
        }
        return user;
    }

    public Long create(String username, String email, String password, String role) throws SQLException {
        ValidationUtil.requireText(username, "Tên người dùng", 100);
        ValidationUtil.requireEmail(email);
        ValidationUtil.requirePassword(password);
        ValidationUtil.oneOf(role, "Vai trò", student, admin);

        if (repository.findByUsername(username).isPresent()) {
            throw new IllegalArgumentException("Tên người dùng đã tồn tại.");
        }
        if (repository.findByEmail(email).isPresent()) {
            throw new IllegalArgumentException("Email đã tồn tại.");
        }

        User user = new User(username, email, password, role);
        return repository.insert(user);
    }

    public boolean updateProfile(Long userId, String username, String email) throws SQLException {
        ValidationUtil.requireId(userId);
        ValidationUtil.requireText(username, "Tên người dùng", 100);
        ValidationUtil.requireEmail(email);

        Optional<User> existingUser = repository.findById(userId);
        if (existingUser.isEmpty()) {
            return false;
        }
        User user = existingUser.get();
        if (username.equals(user.getUsername()) && email.equals(user.getEmail())) {
            return false;
        }
        if (repository.findByUsername(username).isPresent() && !username.equals(user.getUsername())) {
            throw new IllegalArgumentException("Tên người dùng đã tồn tại.");
        }
        if (repository.findByEmail(email).isPresent() && !email.equals(user.getEmail())) {
            throw new IllegalArgumentException("Email đã tồn tại.");
        }
        return repository.update(userId, username, email) > 0;
    }

    public boolean updatePassword(Long userId, String password) throws SQLException {
        ValidationUtil.requireId(userId);
        ValidationUtil.requirePassword(password);

        Optional<User> existingUser = repository.findById(userId);
        if (existingUser.isEmpty()) {
            return false;
        }
        if (PasswordUtil.verifyPassword(password, existingUser.get().getPasswordHash())) {
            return false;
        }
        return repository.updatePassword(userId, PasswordUtil.hashPassword(password)) > 0;
    }

    public UpdateStatusResult updateStatus(Long userId, String status) throws SQLException {
        ValidationUtil.requireId(userId);
        ValidationUtil.oneOf(status, "Trạng thái", active, locked, disabled);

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

    public boolean delete(Long userId) throws SQLException {
        ValidationUtil.requireId(userId);
        
        return repository.delete(userId) > 0;
    }
}