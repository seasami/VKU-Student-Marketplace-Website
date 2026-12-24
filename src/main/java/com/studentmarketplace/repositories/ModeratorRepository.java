package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Optional;

import com.studentmarketplace.models.Moderator;

public class ModeratorRepository {
    public boolean createDefaultProfile(Connection connection, Long id) throws SQLException {
        try (var statement = connection.prepareStatement("""
                INSERT INTO moderator (user_id)
                SELECT user_id FROM app_user WHERE user_id = ? AND role = 'MODERATOR'
                """)) {
            statement.setLong(1, id);
            return statement.executeUpdate() == 1;
        }
    }

    public Optional<Moderator> findById(Long id) throws SQLException {
        try (var connection = DatabaseConnection.getConnection();
             var statement = connection.prepareStatement("SELECT * FROM moderator WHERE user_id = ?")) {
            statement.setLong(1, id);
            try (var row = statement.executeQuery()) {
                if (!row.next()) return Optional.empty();
                return Optional.of(new Moderator(id, row.getString("fullname"), row.getString("gender"),
                        row.getObject("dob", LocalDate.class), row.getString("moderator_code"),
                        row.getString("department"), row.getString("phone")));
            }
        }
    }

    public void update(Moderator profile) throws SQLException {
        try (var connection = DatabaseConnection.getConnection();
             var statement = connection.prepareStatement("""
                     UPDATE moderator SET fullname=?, gender=?, dob=?, moderator_code=?, department=?, phone=?
                     WHERE user_id=?
                     """)) {
            statement.setString(1, profile.fullName());
            statement.setString(2, profile.gender());
            statement.setObject(3, profile.dob());
            statement.setString(4, profile.moderatorCode());
            statement.setString(5, profile.department());
            statement.setString(6, profile.phone());
            statement.setLong(7, profile.userId());
            if (statement.executeUpdate() != 1) throw new IllegalStateException("Không thể cập nhật hồ sơ kiểm duyệt viên.");
        }
    }
}
