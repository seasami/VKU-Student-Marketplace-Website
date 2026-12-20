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

public class StudentService {
    private static final int DUPLICATE_KEY_ERROR = 1062;

    public record StudentSearchResult(Long userId, String username, String fullName, String faculty, String major) {
    }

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

    public StudentService() {
        this.repository = new StudentRepository();
        this.userRepository = new UserRepository();
    }

    public Optional<Student> findById(Long studentId, HttpServletRequest request, AuthService authService)
            throws SQLException {
        authService.requireAdmin(request, "xem thông tin sinh viên");
        return repository.findById(studentId);
    }

    public Optional<Student> findByUsername(String username, HttpServletRequest request, AuthService authService)
            throws SQLException {
        authService.requireAdmin(request, "xem thông tin sinh viên");
        return repository.findByUsername(username);
    }

    public List<Student> search(String fullName, String studentCode, String gender, String phone, String faculty,
                                String major, HttpServletRequest request, AuthService authService) throws SQLException {
        authService.requireAdmin(request, "tìm kiếm sinh viên bằng bộ lọc quản trị");
        return repository.search(fullName, studentCode, gender, phone, faculty, major);
    }

    public List<StudentSearchResult> search(String username, String phone, HttpServletRequest request,
                                           AuthService authService) throws SQLException {
        Long userId = authService.requireProfileCompleted(request);
        String searchUsername = username == null || username.isBlank() ? null : username.strip();
        String searchPhone = phone == null || phone.isBlank() ? null : phone.strip();

        return repository.searchActiveStudents(userId, searchUsername, searchPhone).stream()
                .map(student -> new StudentSearchResult(student.getUserId(), student.getUsername(),
                        student.getFullName(), student.getFaculty(), student.getMajor()))
                .toList();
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

    public boolean createProfile(Long userId, String fullName, String gender, LocalDate dob, String studentCode,
                                 String faculty, String major, String phone, String bio, HttpServletRequest request,
                                 AuthService authService) throws SQLException {
        authService.requireAdmin(request, "tạo hồ sơ sinh viên");
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Người dùng không tồn tại."));
        if (!"STUDENT".equalsIgnoreCase(user.getRole())) {
            throw new IllegalArgumentException("Tài khoản không có quyền thực hiện chức năng này.");
        }

        if (repository.search(null, studentCode, null, null, null, null).size() > 0) {
            throw new IllegalArgumentException("Mã sinh viên đã tồn tại.");
        } else if (repository.search(null, null, null, phone, null, null).size() > 0) {
            throw new IllegalArgumentException("Số điện thoại đã tồn tại.");
        }

        ValidationUtil.requireAge(dob);

        bio = ValidationUtil.normalizeBio(bio);

        Student student = new Student(userId, null, null, null, "STUDENT", "ACTIVE", null, null,
                fullName, gender, dob, studentCode, faculty, major, phone, bio);

        try {
            return repository.createStudent(student);
        } catch (SQLException exception) {
            if (exception.getErrorCode() == DUPLICATE_KEY_ERROR) {
                throw new IllegalArgumentException("Hồ sơ sinh viên đã tồn tại.", exception);
            }
            throw exception;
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

    public boolean deleteProfile(Long userId, HttpServletRequest request, AuthService authService) throws SQLException {
        authService.requireAdmin(request, "xóa hồ sơ sinh viên");
        if (repository.delete(userId) == 1) {
            return true;
        }
        UserService.requireDisabledAccount(userRepository, userId, "xóa hồ sơ sinh viên");
        if (repository.findById(userId).isPresent()) {
            throw new IllegalStateException("Trạng thái tài khoản đã thay đổi trong khi xóa hồ sơ. Vui lòng thử lại.");
        }
        throw new IllegalArgumentException("Không tìm thấy hồ sơ sinh viên với ID " + userId + ".");
    }
}