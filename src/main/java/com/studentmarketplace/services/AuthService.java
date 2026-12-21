package com.studentmarketplace.services;

import java.io.Serializable;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.util.WebUtils;
import com.studentmarketplace.models.Admin;
import com.studentmarketplace.models.Student;
import com.studentmarketplace.models.User;
import com.studentmarketplace.repositories.AdminRepository;
import com.studentmarketplace.repositories.ModeratorRepository;
import com.studentmarketplace.repositories.StudentRepository;
import com.studentmarketplace.repositories.UserRepository;
import com.studentmarketplace.utilities.PasswordUtil;
import com.studentmarketplace.utilities.ValidationUtil;

public class AuthService {
    private static final String LOGIN_SESSION = AuthService.class.getName() + ".loginSession";
    private static final String STUDENT = "STUDENT";
    private static final String MODERATOR = "MODERATOR";
    private static final String ADMIN = "ADMIN";
    private static final String ACTIVE = "ACTIVE";

    public enum LoginResult {
        SUCCESS,
        INVALID_CREDENTIALS,
        ACCOUNT_INACTIVE
    }

    private record LoginSession(Long userId, long version, String credential) implements Serializable {}
    public record SessionProfile(String role, boolean completed) {}

    public record HeaderAccount(Long userId, String username, boolean student, boolean moderator, boolean passwordEnabled) {}

    private static class ProfileIncompleteException extends IllegalStateException {
        ProfileIncompleteException(String message) {
            super(message);
        }
    }

    public static class LoginRequiredException extends SecurityException {
        public LoginRequiredException() {
            super("Bạn cần đăng nhập để thực hiện thao tác này.");
        }
    }

    private final UserService userService = new UserService();
    private final UserRepository userRepository = new UserRepository();
    private final StudentRepository studentRepository = new StudentRepository();
    private final AdminRepository adminRepository = new AdminRepository();
    private final ModeratorRepository moderatorRepository = new ModeratorRepository();
    private final RegistrationVerification registrationVerification;
    private final boolean registrationVerificationEnabled;

    private final LoginAttemptService attempts;
    public final AuthMode mode;

    public AuthService(RegistrationVerification registrationVerification, boolean registrationVerificationEnabled,
                       LoginAttemptService attempts, AuthMode mode) {
        this.mode = mode;
        this.attempts = attempts;
        this.registrationVerification = registrationVerification;
        this.registrationVerificationEnabled = registrationVerificationEnabled;
    }

    public boolean isRegistrationVerificationEnabled() {
        return registrationVerificationEnabled;
    }

    public void sendRegistrationCode(HttpServletRequest request, String email) {
        if (!mode.localStudents() || !registrationVerificationEnabled) {
            throw new IllegalStateException("Chức năng gửi mã xác nhận đang tạm tắt.");
        }
        String address = ValidationUtil.requireVkuEmail(email);
        registrationVerification.sendCode(request.getSession(), address);
    }

    public Long register(HttpServletRequest request, String username, String email, String password, String code)
            throws SQLException {
        if (!mode.localStudents()) throw new SecurityException("Hãy đăng ký bằng Google VKU.");
        String address = ValidationUtil.requireVkuEmail(email);
        if (!registrationVerificationEnabled) {
            return userService.createStudentAccount(username, address, password);
        }
        HttpSession session = request.getSession(false);
        if (session == null) {
            throw new IllegalArgumentException("Hãy yêu cầu mã xác nhận email trước khi đăng ký.");
        }
        synchronized (WebUtils.getSessionMutex(session)) {
            registrationVerification.requireValidCode(session, address, code);
            Long userId = userService.createStudentAccount(username, address, password);
            registrationVerification.clearCode(session);
            return userId;
        }
    }

    public record LoginOutcome(LoginResult result, long retryAfter) {}

    public LoginOutcome login(HttpServletRequest request, String username, String password) throws SQLException {
        Optional<User> account = userRepository.findByUsername(username)
                .filter(user -> mode.localStudents() || staff(user));
        var check = attempts.verify(request.getRemoteAddr(), account.orElse(null), password);
        if (!check.valid()) return new LoginOutcome(LoginResult.INVALID_CREDENTIALS, check.retryAfter());
        if (account.get().getRole() == null) {
            throw new IllegalStateException("Tài khoản chưa được gán vai trò.");
        }
        User user = account.get();
        if (!ACTIVE.equals(user.getStatus())) {
            return new LoginOutcome(LoginResult.ACCOUNT_INACTIVE, 0);
        }

        startSession(request, user);
        return new LoginOutcome(LoginResult.SUCCESS, 0);
    }

    void startSession(HttpServletRequest request, User user) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            session = request.getSession();
        } else {
            request.changeSessionId();
        }
        session.removeAttribute(GoogleAccountService.PENDING);
        session.removeAttribute(GOOGLE_RESET);
        session.setAttribute(LOGIN_SESSION, snapshot(user));
    }

    boolean complete(User user) throws SQLException {
        try {
            requireProfileCompleted(user);
            return true;
        } catch (ProfileIncompleteException e) {
            return false;
        }
    }

    public boolean isLoggedIn(HttpServletRequest request) throws SQLException {
        return findActiveSessionUser(request).isPresent();
    }

    public boolean isStudent(HttpServletRequest request) throws SQLException {
        return findActiveSessionUser(request).filter(user -> STUDENT.equals(user.getRole())).isPresent();
    }

    private static boolean staff(User user) {
        return ADMIN.equals(user.getRole()) || MODERATOR.equals(user.getRole());
    }

    public boolean isModerator(HttpServletRequest request) throws SQLException {
        return findActiveSessionUser(request).filter(user -> MODERATOR.equals(user.getRole())).isPresent();
    }

    public boolean isStaff(HttpServletRequest request) throws SQLException {
        return findActiveSessionUser(request).filter(AuthService::staff).isPresent();
    }

    public Long requireStaff(HttpServletRequest request) throws SQLException {
        User user = requireActiveAccount(request);
        if (!staff(user)) throw new SecurityException("Chỉ nhân sự kiểm duyệt được thực hiện thao tác này.");
        requireProfileCompleted(user);
        return user.getUserId();
    }

    public boolean isAdmin(HttpServletRequest request) throws SQLException {
        return findActiveSessionUser(request).filter(user -> ADMIN.equals(user.getRole())).isPresent();
    }

    public Optional<SessionProfile> getSessionProfile(HttpServletRequest request) throws SQLException {
        var account = findActiveSessionUser(request);
        if (account.isEmpty()) {
            return Optional.empty();
        }
        User user = account.get();
        try {
            requireProfileCompleted(user);
            return Optional.of(new SessionProfile(user.getRole(), true));
        } catch (ProfileIncompleteException exception) {
            return Optional.of(new SessionProfile(user.getRole(), false));
        }
    }

    public boolean hasCompletedProfile(HttpServletRequest request) throws SQLException {
        return getSessionProfile(request).map(SessionProfile::completed).orElse(false);
    }

    public Optional<String> getAccountStatus(HttpServletRequest request) throws SQLException {
        return findSessionUser(request).map(User::getStatus);
    }

    public Long getCurrentUserId(HttpServletRequest request) throws SQLException {
        return requireActiveAccount(request).getUserId();
    }

    public Optional<Long> findCurrentUserId(HttpServletRequest request) throws SQLException {
        return findActiveSessionUser(request).map(User::getUserId);
    }

    public Optional<HeaderAccount> getHeaderAccount(HttpServletRequest request) throws SQLException {
        return findActiveSessionUser(request)
                .map(user -> new HeaderAccount(user.getUserId(), user.getUsername(), STUDENT.equals(user.getRole()),
                        MODERATOR.equals(user.getRole()), passwordEnabled(user)));
    }

    private boolean passwordEnabled(User user) {
        return staff(user) || (mode.localStudents() && !"!google".equals(user.getPasswordHash()));
    }

    public boolean canChangePassword(HttpServletRequest request) throws SQLException {
        return findActiveSessionUser(request).filter(this::passwordEnabled).isPresent();
    }

    public void changePassword(HttpServletRequest request, String currentPassword, String newPassword)
            throws SQLException {
        User user = requireActiveAccount(request);
        if (!passwordEnabled(user)) throw new SecurityException("Tài khoản dùng Google để đăng nhập.");
        if (!PasswordUtil.verifyPassword(currentPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("Mật khẩu hiện tại không đúng.");
        }
        if (!userService.updatePasswordIfUnchanged(user, newPassword)) {
            throw new IllegalStateException("Mật khẩu hoặc trạng thái tài khoản đã thay đổi. Vui lòng thử lại.");
        }
        startSession(request, user);
    }

    private static final String STAFF_RESET = LOGIN_SESSION + ".staffReset";
    private static final String GOOGLE_RESET = LOGIN_SESSION + ".googleReset";
    private record Proof(LoginSession account, java.time.Instant until) implements Serializable {}

    private static LoginSession snapshot(User user) {
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            return new LoginSession(user.getUserId(), user.getSessionVersion(), java.util.HexFormat.of().formatHex(
                    digest.digest(user.getPasswordHash().getBytes(java.nio.charset.StandardCharsets.UTF_8))));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    void googleVerified(HttpServletRequest request, User user) {
        request.getSession().setAttribute(GOOGLE_RESET, new Proof(snapshot(user), java.time.Instant.now().plusSeconds(300)));
    }

    public boolean googleVerified(HttpServletRequest request) throws SQLException {
        var session = request.getSession(false);
        return session != null && session.getAttribute(GOOGLE_RESET) instanceof Proof proof
                && java.time.Instant.now().isBefore(proof.until())
                && findActiveSessionUser(request).filter(u -> "STUDENT".equals(u.getRole())
                    && proof.account().equals(snapshot(u))).isPresent();
    }

    public void requestReset(HttpServletRequest request, String email) throws SQLException {
        ValidationUtil.requireEmail(email);
        var user = userRepository.findByEmail(email).filter(u -> staff(u) && ACTIVE.equals(u.getStatus())
                && email.equalsIgnoreCase(u.getEmail())).orElse(null);
        var session = request.getSession();
        synchronized (WebUtils.getSessionMutex(session)) {
            registrationVerification.sendReset(session, user == null ? email : user.getEmail(), user != null);
            session.setAttribute(STAFF_RESET, user == null ? null : snapshot(user));
        }
    }

    public void resetPassword(HttpServletRequest request, String email, String code, String password) throws SQLException {
        ValidationUtil.requirePassword(password);
        var session = request.getSession();
        synchronized (WebUtils.getSessionMutex(session)) {
            User user;
            if (email == null) {
                if (!mode.localStudents() || !googleVerified(request)) throw new SecurityException("Hãy xác thực lại Google VKU.");
                user = requireActiveAccount(request);
                var proof = (Proof) session.getAttribute(GOOGLE_RESET);
                session.removeAttribute(GOOGLE_RESET);
                if (!proof.account().equals(snapshot(user))) throw new LoginRequiredException();
            } else {
                ValidationUtil.requireEmail(email);
                registrationVerification.consumeReset(session, email, code);
                user = userRepository.findByEmail(email).filter(u -> staff(u) && ACTIVE.equals(u.getStatus())
                        && snapshot(u).equals(session.getAttribute(STAFF_RESET))).orElseThrow(LoginRequiredException::new);
                session.removeAttribute(STAFF_RESET);
            }
            if (!userService.updatePasswordIfUnchanged(user, password)) throw new LoginRequiredException();
            if (email == null) startSession(request, user);
            else session.invalidate();
        }
    }

    public Long requireAdmin(HttpServletRequest request, String action) throws SQLException {
        User user = requireActiveAccount(request);
        if (!ADMIN.equals(user.getRole())) {
            throw new SecurityException("Chỉ quản trị viên mới có quyền " + action + ".");
        }
        requireProfileCompleted(user);
        return user.getUserId();
    }

    public Long requireProfileCompleted(HttpServletRequest request) throws SQLException {
        User user = requireActiveAccount(request);
        requireProfileCompleted(user);
        return user.getUserId();
    }

    public Long requireStudentProfile(HttpServletRequest request) throws SQLException {
        User user = requireActiveAccount(request);
        if (!STUDENT.equals(user.getRole())) {
            throw new SecurityException("Chức năng này dành cho sinh viên.");
        }
        requireProfileCompleted(user);
        return user.getUserId();
    }

    private void requireProfileCompleted(User user) throws SQLException {
        List<String> missing = new ArrayList<>();
        if (STUDENT.equals(user.getRole())) {
            Student profile = studentRepository.findById(user.getUserId())
                    .orElseThrow(() -> new ProfileIncompleteException("Tài khoản của bạn chưa có hồ sơ sinh viên. Hãy cập nhật hồ sơ của mình."));
            addMissing(missing, profile.getFullName(), "họ tên");
            addMissing(missing, profile.getGender(), "giới tính");
            if (profile.getDob() == null) {
                missing.add("ngày sinh");
            }
            addMissing(missing, profile.getStudentCode(), "mã sinh viên");
            addMissing(missing, profile.getFaculty(), "khoa");
            addMissing(missing, profile.getMajor(), "ngành học");
            addMissing(missing, profile.getPhone(), "số điện thoại");
        } else if (MODERATOR.equals(user.getRole())) {
            var profile = moderatorRepository.findById(user.getUserId())
                    .orElseThrow(() -> new ProfileIncompleteException("Chưa có hồ sơ kiểm duyệt viên."));
            addMissing(missing, profile.fullName(), "họ tên");
            addMissing(missing, profile.gender(), "giới tính");
            if (profile.dob() == null) missing.add("ngày sinh");
            addMissing(missing, profile.moderatorCode(), "mã kiểm duyệt viên");
            addMissing(missing, profile.department(), "phòng ban");
            addMissing(missing, profile.phone(), "số điện thoại");
        } else if (ADMIN.equals(user.getRole())) {
            Admin profile = adminRepository.findById(user.getUserId())
                    .orElseThrow(() -> new ProfileIncompleteException("Tài khoản của bạn chưa có hồ sơ quản trị viên. Hãy cập nhật hồ sơ của mình."));
            addMissing(missing, profile.getFullName(), "họ tên");
            addMissing(missing, profile.getGender(), "giới tính");
            if (profile.getDob() == null) {
                missing.add("ngày sinh");
            }
            addMissing(missing, profile.getAdminCode(), "mã quản trị viên");
            addMissing(missing, profile.getDepartment(), "phòng ban");
            addMissing(missing, profile.getPhone(), "số điện thoại");
        } else {
            throw new SecurityException("Vai trò tài khoản không hợp lệ để kiểm tra hồ sơ.");
        }
        if (!missing.isEmpty()) {
            throw new ProfileIncompleteException("Vui lòng bổ sung thông tin hồ sơ còn thiếu (" + String.join(", ", missing) + ").");
        }
    }

    private static void addMissing(List<String> missing, String value, String field) {
        if (value == null || value.isBlank()) {
            missing.add(field);
        }
    }

    User requireAccountOwner(HttpServletRequest request, Long userId) throws SQLException {
        User user = requireActiveAccount(request);
        ValidationUtil.requireId(userId);
        if (!userId.equals(user.getUserId())) {
            throw new SecurityException("Bạn chỉ có quyền chỉnh sửa hồ sơ của chính mình.");
        }
        return user;
    }

    User requireActiveAccount(HttpServletRequest request) throws SQLException {
        User user = findSessionUser(request)
                .orElseThrow(LoginRequiredException::new);
        switch (user.getStatus()) {
            case ACTIVE:
                return user;
            case "LOCKED":
                throw new SecurityException("Tài khoản của bạn đang bị khóa.");
            case "DISABLED":
                throw new SecurityException("Tài khoản của bạn đã bị vô hiệu hóa.");
            default:
                throw new SecurityException("Trạng thái tài khoản không hợp lệ.");
        }
    }

    public void makeAdmin(HttpServletRequest request, Long userId) throws SQLException {
        requireAdmin(request, "gán quyền quản trị viên");
        ValidationUtil.requireId(userId);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản với ID: " + userId));
        if (ADMIN.equals(user.getRole())) {
            throw new IllegalStateException("Tài khoản đã là quản trị viên.");
        }
        user.setRole(ADMIN);
        userRepository.updateRole(user.getUserId(), ADMIN);
    }

    public void logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    private Optional<User> findActiveSessionUser(HttpServletRequest request) throws SQLException {
        return findSessionUser(request).filter(user -> ACTIVE.equals(user.getStatus()));
    }

    private Optional<User> findSessionUser(HttpServletRequest request) throws SQLException {
        HttpSession session = request.getSession(false);
        if (session != null && session.getAttribute(LOGIN_SESSION) instanceof LoginSession loginSession) {
            return userRepository.findById(loginSession.userId())
                    .filter(user -> snapshot(user).equals(loginSession));
        }
        return Optional.empty();
    }
}
