package repositories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import models.Student;

public class StudentRepository {
    public List<Student> all() throws SQLException {
        String sql = "SELECT * FROM user INNER JOIN student ON user.user_id = student.user_id";
        List<Student> students = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                students.add(mapStudent(resultSet));
            }
        }
        return students;
    }

    public Optional<Student> findById(Long id) throws SQLException {
        String sql = "SELECT * FROM user INNER JOIN student ON user.user_id = student.user_id WHERE user.user_id = ?";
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

    public Optional<Student> findByUsername(String username) throws SQLException {
        String sql = "SELECT * FROM user INNER JOIN student ON user.user_id = student.user_id WHERE user.username = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapStudent(resultSet));
                }
            }
        }
        return Optional.empty();
    }

    public List<Student> search(String fullName, String studentCode, String gender, String phone, String faculty, String major) throws SQLException {
        String sql = "SELECT * FROM user INNER JOIN student ON user.user_id = student.user_id WHERE 1=1";
        List<Object> parameters = new ArrayList<>();

        if (fullName != null && !fullName.isBlank()) {
            sql += " AND student.fullname LIKE ?";
            parameters.add("%" + fullName + "%");
        }
        if (studentCode != null && !studentCode.isEmpty()) {
            sql += " AND student.student_code LIKE ?";
            parameters.add("%" + studentCode + "%");
        }
        if (gender != null && !gender.isEmpty()) {
            sql += " AND student.gender = ?";
            parameters.add(gender);
        }
        if (phone != null && !phone.isEmpty()) {
            sql += " AND student.phone LIKE ?";
            parameters.add("%" + phone + "%");
        }
        if (faculty != null && !faculty.isBlank()) {
            sql += " AND student.faculty LIKE ?";
            parameters.add("%" + faculty + "%");
        }
        if (major != null && !major.isBlank()) {
            sql += " AND student.major LIKE ?";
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
        String sql = "INSERT INTO student (user_id, fullname, gender, dob, student_code, faculty, major, phone, bio) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, student.getUserId());
            statement.setString(2, student.getFullName());
            statement.setString(3, student.getGender());
            statement.setObject(4, student.getDob());
            statement.setString(5, student.getStudentCode());
            statement.setString(6, student.getFaculty());
            statement.setString(7, student.getMajor());
            statement.setString(8, student.getPhone());
            statement.setString(9, student.getBio());
            int affectedRows = statement.executeUpdate();
            return affectedRows > 0;
        }
    }

    public int update(Student student) throws SQLException {
        String sql = "UPDATE student JOIN user ON student.user_id = user.user_id SET student.fullname = ?, student.gender = ?, student.dob = ?, student.student_code = ?, student.faculty = ?, student.major = ?, student.phone = ?, student.bio = ?, user.username = ?, user.password = ?, user.role = ? WHERE student.student_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, student.getFullName());
            statement.setString(2, student.getGender());
            statement.setObject(3, student.getDob());
            statement.setString(4, student.getStudentCode());
            statement.setString(5, student.getFaculty());
            statement.setString(6, student.getMajor());
            statement.setString(7, student.getPhone());
            statement.setString(8, student.getBio());
            statement.setString(9, student.getUsername());
            statement.setString(10, student.getPasswordHash());
            statement.setString(11, student.getRole());
            statement.setString(12, student.getStudentCode());
            return statement.executeUpdate();
        }
    }

    public int delete(Long userId) throws SQLException {
        String sql = "DELETE FROM student WHERE user_id = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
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
                resultSet.getDate("dob").toLocalDate(),
                resultSet.getString("student_code"),
                resultSet.getString("faculty"),
                resultSet.getString("major"),
                resultSet.getString("phone"),
                resultSet.getString("bio")
        );
    }
}