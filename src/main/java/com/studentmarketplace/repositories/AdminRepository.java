package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studentmarketplace.models.Admin;

public class AdminRepository {
    public List<Admin> all() throws SQLException {
        String sql = "SELECT * FROM user INNER JOIN admin ON user.user_id = admin.user_id";
        List<Admin> admins = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                admins.add(mapAdmin(resultSet));
            }
        }
        return admins;
    }

    public Optional<Admin> findById(Long id) throws SQLException {
        String sql = "SELECT * FROM user INNER JOIN admin ON user.user_id = admin.user_id WHERE user.user_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapAdmin(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<Admin> findByUsername(String username) throws SQLException {
        String sql = "SELECT * FROM user INNER JOIN admin ON user.user_id = admin.user_id WHERE user.username = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapAdmin(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public List<Admin> search(String fullName, String adminCode, String gender, String phone, String department) throws SQLException {
        String sql = "SELECT * FROM user INNER JOIN admin ON user.user_id = admin.user_id WHERE 1=1";
        List<Object> parameters = new ArrayList<>();

        if (fullName != null && !fullName.isBlank()) {
            sql += " AND admin.fullname LIKE ?";
            parameters.add("%" + fullName + "%");
        }
        if (adminCode != null && !adminCode.isBlank()) {
            sql += " AND admin.admin_code LIKE ?";
            parameters.add("%" + adminCode + "%");
        }
        if (gender != null && !gender.isBlank()) {
            sql += " AND admin.gender = ?";
            parameters.add(gender);
        }
        if (phone != null && !phone.isBlank()) {
            sql += " AND admin.phone LIKE ?";
            parameters.add("%" + phone + "%");
        }
        if (department != null && !department.isBlank()) {
            sql += " AND admin.department LIKE ?";
            parameters.add("%" + department + "%");
        }

        List<Admin> admins = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            for (int i = 0; i < parameters.size(); i++) {
                statement.setObject(i + 1, parameters.get(i));
            }

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    admins.add(mapAdmin(resultSet));
                }
            }
        }
        return admins;
    }

    public boolean createDefaultProfile(Connection connection, Long userId) throws SQLException {
        String sql = """
                INSERT INTO admin (user_id, gender)
                SELECT user_id, NULL FROM user WHERE user_id = ? AND role IN ('ADMIN','MODERATOR')
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            return statement.executeUpdate() == 1;
        }
    }

    public boolean createAdmin(Admin admin) throws SQLException {
        String sql = """
                INSERT INTO admin (user_id, fullname, gender, dob, admin_code, department, phone)
                SELECT u.user_id, ?, ?, ?, ?, ?, ?
                FROM user AS u
                WHERE u.user_id = ? AND u.role = 'ADMIN'
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, admin.getFullName());
            statement.setString(2, admin.getGender());
            statement.setObject(3, admin.getDob());
            statement.setString(4, admin.getAdminCode());
            statement.setString(5, admin.getDepartment());
            statement.setString(6, admin.getPhone());
            statement.setLong(7, admin.getUserId());
            int rowsAffected = statement.executeUpdate();
            return rowsAffected > 0;
        }
    }

    public int update(Admin admin) throws SQLException {
        String sql = "UPDATE admin SET fullname = ?, gender = ?, dob = ?, admin_code = ?, department = ?, phone = ? WHERE user_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, admin.getFullName());
            statement.setString(2, admin.getGender());
            statement.setObject(3, admin.getDob());
            statement.setString(4, admin.getAdminCode());
            statement.setString(5, admin.getDepartment());
            statement.setString(6, admin.getPhone());
            statement.setLong(7, admin.getUserId());
            return statement.executeUpdate();
        }
    }

    public int delete(Long userId) throws SQLException {
        String sql = """
                DELETE a FROM admin AS a
                INNER JOIN user AS u ON u.user_id = a.user_id
                WHERE a.user_id = ? AND u.status = 'DISABLED'
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            return statement.executeUpdate();
        }
    }

    private Admin mapAdmin(ResultSet resultSet) throws SQLException {
        return new Admin(
                resultSet.getLong("user_id"),
                resultSet.getString("username"),
                resultSet.getString("email"),
                resultSet.getString("password_hash"),
                resultSet.getString("role"),
                resultSet.getString("status"),
                resultSet.getTimestamp("created_at").toLocalDateTime(),
                resultSet.getTimestamp("updated_at").toLocalDateTime(),
                resultSet.getString("fullname"),
                resultSet.getString("gender"),
                resultSet.getObject("dob", java.time.LocalDate.class),
                resultSet.getString("admin_code"),
                resultSet.getString("department"),
                resultSet.getString("phone")
        );
    }
}
