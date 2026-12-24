package com.studentmarketplace.repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.studentmarketplace.models.Student;

public class StudentRepository {

    public Optional<Student> findById(Long id) throws SQLException {
        String sql = "SELECT * FROM app_user INNER JOIN student ON app_user.user_id = student.user_id WHERE app_user.user_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapStudent(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public List<Student> search(String fullName, String studentCode, String gender, String phone, String faculty, String major) throws SQLException {
        String sql = "SELECT * FROM app_user INNER JOIN student ON app_user.user_id = student.user_id WHERE 1=1";
        List<Object> parameters = new ArrayList<>();

        if (fullName != null && !fullName.isBlank()) {
            sql += " AND student.fullname ILIKE ?";
            parameters.add("%" + fullName + "%");
        }
        if (studentCode != null && !studentCode.isEmpty()) {
            sql += " AND student.student_code ILIKE ?";
            parameters.add("%" + studentCode + "%");
        }
        if (gender != null && !gender.isEmpty()) {
            sql += " AND student.gender = ?";
            parameters.add(gender);
        }
        if (phone != null && !phone.isEmpty()) {
            sql += " AND student.phone ILIKE ?";
            parameters.add("%" + phone + "%");
        }
        if (faculty != null && !faculty.isBlank()) {
            sql += " AND student.faculty ILIKE ?";
            parameters.add("%" + faculty + "%");
        }
        if (major != null && !major.isBlank()) {
            sql += " AND student.major ILIKE ?";
            parameters.add("%" + major + "%");
        }

        List<Student> students = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            for (int i = 0; i < parameters.size(); i++) {
                statement.setObject(i + 1, parameters.get(i));
            }

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    students.add(mapStudent(resultSet));
                }
            }
        }
        return students;
    }

    public boolean createStudent(Student student) throws SQLException {
        try (var connection = DatabaseConnection.getConnection()) {
            return createStudent(connection, student);
        }
    }

    public boolean createStudent(Connection connection, Student student) throws SQLException {
        String sql = """
                INSERT INTO student (user_id, fullname, gender, dob, student_code, faculty, major, phone, bio)
                SELECT u.user_id, ?, ?, ?, ?, ?, ?, ?, ?
                FROM app_user AS u
                WHERE u.user_id = ? AND u.role = 'STUDENT'
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, student.getFullName());
            statement.setString(2, student.getGender());
            statement.setObject(3, student.getDob());
            statement.setString(4, student.getStudentCode());
            statement.setString(5, student.getFaculty());
            statement.setString(6, student.getMajor());
            statement.setString(7, student.getPhone());
            statement.setString(8, student.getBio());
            statement.setLong(9, student.getUserId());
            int rowsAffected = statement.executeUpdate();
            return rowsAffected > 0;
        }
    }

    public int update(Student student) throws SQLException {
        try (var connection = DatabaseConnection.getConnection()) {
            return update(connection, student);
        }
    }

    public int update(Connection connection, Student student) throws SQLException {
        String sql = "UPDATE student SET fullname = ?, gender = ?, dob = ?, student_code = ?, faculty = ?, major = ?, phone = ?, bio = ? WHERE user_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, student.getFullName());
            statement.setString(2, student.getGender());
            statement.setObject(3, student.getDob());
            statement.setString(4, student.getStudentCode());
            statement.setString(5, student.getFaculty());
            statement.setString(6, student.getMajor());
            statement.setString(7, student.getPhone());
            statement.setString(8, student.getBio());
            statement.setLong(9, student.getUserId());
            return statement.executeUpdate();
        }
    }

    private Student mapStudent(ResultSet resultSet) throws SQLException {
        return new Student(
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
                resultSet.getString("student_code"),
                resultSet.getString("faculty"),
                resultSet.getString("major"),
                resultSet.getString("phone"),
                resultSet.getString("bio")
        );
    }
}
