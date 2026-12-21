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

    private String verifiedEmail(OidcIdToken token) {
        if (!auth.mode.googleEnabled() || !Boolean.TRUE.equals(token.getEmailVerified())
                || !"vku.udn.vn".equalsIgnoreCase(token.getClaimAsString("hd"))) {
            throw new SecurityException("Cần tài khoản Google VKU.");
        }
        String email = ValidationUtil.requireVkuEmail(token.getEmail());
        String subject = token.getSubject();
        ValidationUtil.requireText(subject, "Google ID", 255);
        return email;
    }

    private static final String LINK = GoogleAccountService.class.getName() + ".settingsLink";
    private record LinkIntent(Long userId, String state, boolean reset, Instant expires) implements Serializable {}
    public record LinkStatus(String email, boolean linked, boolean enabled, boolean eligible) {}

    public LinkStatus linkStatus(HttpServletRequest request) throws SQLException {
        var user = auth.requireActiveAccount(request);
        if (!"STUDENT".equals(user.getRole())) throw new SecurityException("Chỉ dành cho sinh viên.");
        var identity = JdbcUtil.inTransaction(c -> users.identity(c, user.getEmail(), false).orElseThrow());
        return new LinkStatus(user.getEmail(), identity.subject() != null, auth.mode.googleEnabled(),
                user.getEmail().toLowerCase(java.util.Locale.ROOT).endsWith("@vku.udn.vn"));
    }

    public void startLink(HttpServletRequest request, String state) throws SQLException {
        var status = linkStatus(request);
        if (!status.enabled() || !status.eligible() || status.linked()) {
            throw new SecurityException("Không thể liên kết tài khoản này.");
        }
        request.getSession().setAttribute(LINK, new LinkIntent(auth.getCurrentUserId(request), state, false,
                Instant.now().plusSeconds(900)));
    }

    public void startReset(HttpServletRequest request, String state) throws SQLException {
        if (!auth.mode.localStudents() || !linkStatus(request).linked()) throw new SecurityException("Hãy liên kết Google VKU.");
        request.getSession().setAttribute(LINK, new LinkIntent(auth.getCurrentUserId(request), state, true,
                Instant.now().plusSeconds(300)));
    }

    public boolean isLinkCallback(HttpServletRequest request) {
        var session = request.getSession(false);
        return session != null && session.getAttribute(LINK) instanceof LinkIntent intent
                && intent.state().equals(request.getParameter("state"));
    }

    public String cancelLink(HttpServletRequest request) {
        request.getSession().removeAttribute(LINK);
        return "/account/settings?googleLink=cancelled#google-link";
    }

    public String finishLink(HttpServletRequest request, OidcIdToken token) throws SQLException {
        var session = request.getSession(false);
        var intent = (LinkIntent) session.getAttribute(LINK);
        session.removeAttribute(LINK);
        String result = "failed";
        if (intent != null && intent.state().equals(request.getParameter("state"))
                && Instant.now().isBefore(intent.expires())) {
            try {
                String email = verifiedEmail(token);
                var user = auth.requireActiveAccount(request);
                if (!intent.userId().equals(user.getUserId()) || !"STUDENT".equals(user.getRole())) {
                    throw new SecurityException();
                }
                if (!email.equalsIgnoreCase(user.getEmail())) {
                    result = "mismatch";
                } else {
                    JdbcUtil.inTransaction(c -> {
                        var identity = users.identity(c, email, true).orElseThrow(SecurityException::new);
                        check(identity, email, token.getSubject());
                        if (!intent.userId().equals(identity.user().getUserId())
                                || user.getSessionVersion() != identity.user().getSessionVersion()
                                || !user.getPasswordHash().equals(identity.user().getPasswordHash())) throw new SecurityException();
                        if (intent.reset()) {
                            if (!token.getSubject().equals(identity.subject())) throw new SecurityException();
                            return null;
                        }
                        if (identity.subject() != null) throw new SecurityException();
                        users.bindGoogle(c, intent.userId(), token.getSubject());
                        return null;
                    });
                    if (intent.reset()) {
                        auth.googleVerified(request, user);
                        return "/forgot-password?google";
                    }
                    result = "linked";
                }
            } catch (IllegalArgumentException | SecurityException e) {
                result = "failed";
            } catch (SQLException e) {
                if (e.getErrorCode() != 1062) throw e;
                result = "conflict";
            }
        }
        return "/account/settings?googleLink=" + result + "#google-link";
    }

    public String begin(HttpServletRequest request, OidcIdToken token) throws SQLException {
        if (isLinkCallback(request)) return finishLink(request, token);
        auth.logout(request);
        String email = verifiedEmail(token);
        String subject = token.getSubject();
        Identity identity = JdbcUtil.inTransaction(c -> users.identity(c, email, false).orElse(null));
        if (identity != null) {
            check(identity, email, subject);
            if (identity.subject() != null && auth.complete(identity.user())) {
                auth.startSession(request, identity.user());
                return "/index";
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

    public void finish(HttpServletRequest request, String password, LongFunction<Student> profile) throws SQLException {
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
                    String hash = "!google";
                    if (password != null && !password.isEmpty()) {
                        if (!auth.mode.localStudents()) throw new SecurityException("Chỉ hỗ trợ đăng nhập Google.");
                        ValidationUtil.requirePassword(password);
                        hash = com.studentmarketplace.utilities.PasswordUtil.hashPassword(password);
                    }
                    User created = new User(null, name, p.email(), hash, "STUDENT", "ACTIVE", null, null);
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
