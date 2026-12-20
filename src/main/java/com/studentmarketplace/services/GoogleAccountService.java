package com.studentmarketplace.services;

import java.io.Serializable;
import java.sql.SQLException;
import java.time.Instant;
import java.util.UUID;
import java.util.function.LongFunction;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.stereotype.Service;
import com.studentmarketplace.models.Student;
import com.studentmarketplace.models.User;
import com.studentmarketplace.repositories.StudentRepository;
import com.studentmarketplace.repositories.UserRepository;
import com.studentmarketplace.repositories.UserRepository.Identity;
import com.studentmarketplace.utilities.JdbcUtil;
import com.studentmarketplace.utilities.ValidationUtil;

@Service
public class GoogleAccountService {
    static final String PENDING = GoogleAccountService.class.getName() + ".pending";
    private final UserRepository users = new UserRepository();
    private final StudentRepository students = new StudentRepository();
    private final AuthService auth;
    private final LoginAttemptService attempts;

    public GoogleAccountService(AuthService auth, LoginAttemptService attempts) {
        this.auth = auth;
        this.attempts = attempts;
    }

    public record Pending(String email, String subject, Long existingId, boolean needsPassword,
                          Instant expires) implements Serializable {}

    public Pending pending(HttpServletRequest request) {
        var session = request.getSession(false);
        if (auth.mode.googleEnabled() && session != null && session.getAttribute(PENDING) instanceof Pending p
                && Instant.now().isBefore(p.expires())) return p;
        return null;
    }

    private void check(Identity identity, String email, String subject) {
        User user = identity.user();
        if (!"STUDENT".equals(user.getRole()) || !"ACTIVE".equals(user.getStatus())
                || !email.equalsIgnoreCase(user.getEmail())
                || (identity.subject() != null && !subject.equals(identity.subject()))) {
            throw new SecurityException("Không thể sử dụng tài khoản này.");
        }
    }

    public String begin(HttpServletRequest request, OidcIdToken token) throws SQLException {
        auth.logout(request);
        if (!auth.mode.googleEnabled() || !Boolean.TRUE.equals(token.getEmailVerified())
                || !"vku.udn.vn".equalsIgnoreCase(token.getClaimAsString("hd"))) {
            throw new SecurityException("Cần tài khoản Google VKU.");
        }
        String email = ValidationUtil.requireVkuEmail(token.getEmail());
        String subject = token.getSubject();
        ValidationUtil.requireText(subject, "Google ID", 255);
        Identity identity = JdbcUtil.inTransaction(c -> users.identity(c, email, false).orElse(null));
        if (identity != null) {
            check(identity, email, subject);
            if (identity.subject() != null && auth.complete(identity.user())) {
                auth.startSession(request, identity.user());
                return "/marketplace";
            }
        }
        boolean link = identity != null && identity.subject() == null;
        request.getSession().setAttribute(PENDING, new Pending(email, subject,
                identity == null ? null : identity.user().getUserId(), link, Instant.now().plusSeconds(900)));
        return link ? "/login" : "/student-profile";
    }

    public AuthService.LoginOutcome link(HttpServletRequest request, String password) throws SQLException {
        Pending p = pending(request);
        if (p == null || !p.needsPassword()) throw new SecurityException("Hãy đăng nhập lại bằng Google.");
        var user = users.findById(p.existingId()).orElseThrow(AuthService.LoginRequiredException::new);
        var result = attempts.verify(request.getRemoteAddr(), user, password);
        if (!result.valid()) return new AuthService.LoginOutcome(AuthService.LoginResult.INVALID_CREDENTIALS, result.retryAfter());
        User linked = JdbcUtil.inTransaction(c -> {
            var identity = users.identity(c, p.email(), true).orElseThrow(AuthService.LoginRequiredException::new);
            check(identity, p.email(), p.subject());
            if (!user.getUserId().equals(identity.user().getUserId())
                    || !user.getPasswordHash().equals(identity.user().getPasswordHash())) {
                throw new SecurityException("Tài khoản đã thay đổi.");
            }
            users.bindGoogle(c, user.getUserId(), p.subject());
            return identity.user();
        });
        if (auth.complete(linked)) {
            auth.startSession(request, linked);
        } else {
            request.getSession().setAttribute(PENDING, new Pending(p.email(), p.subject(), p.existingId(), false, p.expires()));
        }
        return new AuthService.LoginOutcome(AuthService.LoginResult.SUCCESS, 0);
    }

    public void finish(HttpServletRequest request, LongFunction<Student> profile) throws SQLException {
        Pending p = pending(request);
        if (p == null || p.needsPassword()) throw new AuthService.LoginRequiredException();
        Student validated = profile.apply(0L);
        if (validated.getFullName().isBlank() || validated.getStudentCode().isBlank() || validated.getMajor().isBlank()) {
            throw new IllegalArgumentException("Hãy điền đủ thông tin hồ sơ.");
        }
        try {
            User account = JdbcUtil.inTransaction(c -> {
                var identity = users.identity(c, p.email(), true).orElse(null);
                if (p.existingId() == null) {
                    if (identity != null) throw new SecurityException("Hãy đăng nhập lại bằng Google.");
                    String name = p.email().substring(0, p.email().indexOf('@'));
                    if (name.length() > 100) name = name.substring(0, 100);
                    if (users.findByUsername(name).isPresent()) {
                        name = name.substring(0, Math.min(91, name.length())) + "_" + UUID.randomUUID().toString().substring(0, 8);
                    }
                    // Local login is unavailable for accounts created without a password.
                    User created = new User(null, name, p.email(), "!google", "STUDENT", "ACTIVE", null, null);
                    Long id = users.insert(c, created);
                    users.bindGoogle(c, id, p.subject());
                    if (!students.createStudent(c, profile.apply(id))) throw new SQLException("Không thể tạo hồ sơ.");
                    return users.identity(c, p.email(), false).orElseThrow().user();
                }
                if (identity == null || !p.existingId().equals(identity.user().getUserId())
                        || !p.subject().equals(identity.subject())) throw new AuthService.LoginRequiredException();
                check(identity, p.email(), p.subject());
                Student updated = profile.apply(p.existingId());
                if (students.update(c, updated) == 0 && !students.createStudent(c, updated)) {
                    throw new SQLException("Không thể lưu hồ sơ.");
                }
                return identity.user();
            });
            auth.startSession(request, account);
        } catch (SQLException e) {
            if (e.getErrorCode() == 1062) throw new IllegalArgumentException("Tài khoản, mã sinh viên hoặc số điện thoại đã tồn tại.", e);
            throw e;
        }
    }
}
