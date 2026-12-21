package com.studentmarketplace.services;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import jakarta.servlet.http.HttpSession;
import org.springframework.web.util.WebUtils;

public class RegistrationVerification {
    private static final String CHALLENGE = RegistrationVerification.class.getName() + ".challenge";
    private static final String RESET = CHALLENGE + ".reset";
    private static final String NEXT_SEND = RegistrationVerification.class.getName() + ".nextSend";
    private static final Duration CODE_LIFETIME = Duration.ofMinutes(10);
    private static final Duration RESEND_DELAY = Duration.ofMinutes(1);
    private static final int MAX_ATTEMPTS = 5;
    private static final int MAX_SENDS_PER_MINUTE = 100;

    private final RegistrationMailer mailer;
    private final Clock clock;
    private final java.util.concurrent.Executor resetDelivery;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, Instant> resendTimes = new HashMap<>();

    public RegistrationVerification(RegistrationMailer mailer, Clock clock) {
        this(mailer, clock, Runnable::run);
    }

    public RegistrationVerification(RegistrationMailer mailer, Clock clock, java.util.concurrent.Executor resetDelivery) {
        this.resetDelivery = resetDelivery;
        this.mailer = mailer;
        this.clock = clock;
    }

    void sendCode(HttpSession session, String email) {
        issue(session, email, CHALLENGE, true);
    }

    void sendReset(HttpSession session, String email, boolean eligible) {
        mailer.requireConfigured();
        issue(session, email, RESET, eligible);
    }

    private void issue(HttpSession session, String email, String key, boolean eligible) {
        synchronized (WebUtils.getSessionMutex(session)) {
            Instant now = clock.instant();
            if (session.getAttribute(NEXT_SEND) instanceof Instant nextSend && now.isBefore(nextSend)) {
                throw new SendLimitException("Vui lòng chờ 60 giây trước khi yêu cầu gửi lại mã.");
            }
            String addressKey = email.toLowerCase(Locale.ROOT);
            Instant nextSend = reserveSend(addressKey, now);
            session.setAttribute(NEXT_SEND, nextSend);
            String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
            session.removeAttribute(key);
            if (RESET.equals(key)) {
                // Keep response timing independent of whether an account can receive recovery mail.
                resetDelivery.execute(() -> {
                    if (!eligible) return;
                    try {
                        mailer.send(email, code, "đặt lại mật khẩu");
                    } catch (RegistrationMailer.DeliveryException e) {
                        System.getLogger(getClass().getName()).log(System.Logger.Level.WARNING, e.getMessage());
                    }
                });
            } else {
                mailer.send(email, code, "đăng ký");
            }
            session.setAttribute(key,
                    new Challenge(addressKey, eligible ? code : "", clock.instant().plus(CODE_LIFETIME), MAX_ATTEMPTS));
        }
    }

    private synchronized Instant reserveSend(String address, Instant now) {
        resendTimes.values().removeIf(expiry -> !now.isBefore(expiry));
        if (resendTimes.containsKey(address)) {
            throw new SendLimitException("Email này vừa yêu cầu mã. Vui lòng chờ 60 giây trước khi gửi lại.");
        }
        if (resendTimes.size() >= MAX_SENDS_PER_MINUTE) {
            throw new SendLimitException("Đã đạt giới hạn gửi mã. Vui lòng thử lại sau ít phút.");
        }
        Instant nextSend = now.plus(RESEND_DELAY);
        resendTimes.put(address, nextSend);
        return nextSend;
    }

    void requireValidCode(HttpSession session, String email, String code) {
        verify(session, email, code, CHALLENGE);
    }

    void consumeReset(HttpSession session, String email, String code) {
        verify(session, email, code, RESET);
        session.removeAttribute(RESET);
    }

    private void verify(HttpSession session, String email, String code, String key) {
        if (code == null || !code.matches("[0-9]{6}")) {
            throw new IllegalArgumentException("Mã xác nhận phải gồm đúng 6 chữ số.");
        }
        if (!(session.getAttribute(key) instanceof Challenge challenge)
                || !challenge.address().equals(email.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Hãy yêu cầu mã xác nhận cho email này.");
        }
        if (!clock.instant().isBefore(challenge.expiresAt())) {
            session.removeAttribute(key);
            throw new IllegalArgumentException("Mã xác nhận đã hết hạn. Hãy yêu cầu mã mới.");
        }
        if (!challenge.code().equals(code)) {
            int remaining = challenge.attemptsLeft() - 1;
            if (remaining == 0) {
                session.removeAttribute(key);
                throw new IllegalArgumentException("Đã nhập sai mã 5 lần. Hãy yêu cầu mã mới.");
            }
            session.setAttribute(key,
                    new Challenge(challenge.address(), challenge.code(), challenge.expiresAt(), remaining));
            throw new IllegalArgumentException("Mã xác nhận không đúng. Bạn còn " + remaining + " lần thử.");
        }
    }

    void clearCode(HttpSession session) {
        session.removeAttribute(CHALLENGE);
    }

    private record Challenge(String address, String code, Instant expiresAt, int attemptsLeft) {}

    public static class SendLimitException extends RuntimeException {
        public SendLimitException(String message) {
            super(message);
        }
    }
}
