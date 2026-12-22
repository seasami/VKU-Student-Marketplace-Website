package com.studentmarketplace.services;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;
import com.studentmarketplace.models.Student;
import com.studentmarketplace.models.User;
import com.studentmarketplace.repositories.StudentRepository;
import com.studentmarketplace.repositories.UserRepository;
import com.studentmarketplace.utilities.ValidationUtil;

public class StudentProfileService {
    private static final int DUPLICATE_KEY_ERROR = 1062;

    public static final List<String> FACULTIES = List.of(
            "Khoa Khoa học máy tính", "Khoa Kỹ thuật máy tính và Điện tử", "Khoa Kinh tế số",
            "Khoa Trí tuệ nhân tạo và Khoa học dữ liệu");

    public record Username(String value, String nextChange) {}

    public Username username(HttpServletRequest request, AuthService auth, String replacement) throws SQLException {
        return username(auth.requireAccountOwner(request, auth.requireStudentProfile(request)), replacement);
    }

    Username username(User user, String replacement) throws SQLException {
        try {
            return com.studentmarketplace.utilities.JdbcUtil.inTransaction(c -> {
                var identity = userRepository.identity(c, user.getEmail(), true)
                        .orElseThrow(AuthService.LoginRequiredException::new);
                if (!user.getUserId().equals(identity.user().getUserId())) throw new SecurityException("Sai tài khoản.");
                String current = identity.user().getUsername();
                if (replacement == null || replacement.equals(current)) return new Username(current, identity.nextChange());
                if (identity.nextChange() != null) {
                    throw new IllegalStateException("Bạn có thể đổi tên từ " + identity.nextChange() + ".");
                }
                userRepository.rename(c, user.getUserId(), replacement);
                return new Username(replacement, userRepository.identity(c, user.getEmail(), false).orElseThrow().nextChange());
            });
        } catch (SQLException e) {
            if (e.getErrorCode() == DUPLICATE_KEY_ERROR) throw new IllegalArgumentException("Tên người dùng đã tồn tại.", e);
            throw e;
        }
    }

    public record MyProfile(Long userId, String username, String email, String fullName, String gender,
                            LocalDate dob, String studentCode, String faculty, String major, String phone, String bio) {
    }

    private final StudentRepository repository;
    private final UserRepository userRepository;

    public StudentProfileService() {
        this.repository = new StudentRepository();
        this.userRepository = new UserRepository();
    }

    public Optional<MyProfile> getMyProfile(HttpServletRequest request, AuthService authService) throws SQLException {
        User account = authService.requireActiveAccount(request);
        requireStudentRole(account);
        return repository.findById(account.getUserId())
                .map(profile -> new MyProfile(profile.getUserId(), profile.getUsername(), profile.getEmail(),
                        profile.getFullName(), profile.getGender(), profile.getDob(), profile.getStudentCode(),
                        profile.getFaculty(), profile.getMajor(), profile.getPhone(), profile.getBio()));
    }

    private static void requireStudentRole(User account) {
        if (!"STUDENT".equals(account.getRole())) {
            throw new SecurityException("Chỉ tài khoản sinh viên mới có hồ sơ sinh viên.");
        }
    }

    public boolean updateProfile(Long userId, String fullName, String gender, LocalDate dob, String studentCode,
                                 String faculty, String major, String phone, String bio, HttpServletRequest request,
                                 AuthService authService) throws SQLException {
        User account = authService.requireAccountOwner(request, userId);
        requireStudentRole(account);

        if (dob != null) {
            ValidationUtil.requireAge(dob);
        }

        bio = ValidationUtil.normalizeBio(bio);

        studentCode = studentCode == null || studentCode.isBlank() ? null : studentCode;
        phone = phone == null || phone.isBlank() ? null : phone;
        if (studentCode != null && repository.search(null, studentCode, null, null, null, null).stream()
                .anyMatch(s -> !s.getUserId().equals(userId))) {
            throw new IllegalArgumentException("Mã sinh viên đã tồn tại.");
        }
        if (phone != null && repository.search(null, null, null, phone, null, null).stream()
                .anyMatch(s -> !s.getUserId().equals(userId))) {
            throw new IllegalArgumentException("Số điện thoại đã tồn tại.");
        }

        Student student = new Student(userId, null, null, null, "STUDENT", "ACTIVE", null, null,
                fullName, gender, dob, studentCode, faculty, major, phone, bio);

        if (repository.findById(userId).isEmpty()) {
            return repository.createStudent(student);
        }
        return repository.update(student) > 0;
    }
}