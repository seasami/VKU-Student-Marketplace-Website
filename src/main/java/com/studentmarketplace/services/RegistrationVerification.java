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
    private static final String NEXT_SEND = RegistrationVerification.class.getName() + ".nextSend";
    private static final Duration CODE_LIFETIME = Duration.ofMinutes(10);
    private static final Duration RESEND_DELAY = Duration.ofMinutes(1);
    private static final int MAX_ATTEMPTS = 5;
    private static final int MAX_SENDS_PER_MINUTE = 100;

    private final RegistrationMailer mailer;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, Instant> resendTimes = new HashMap<>();

    public RegistrationVerification(RegistrationMailer mailer, Clock clock) {
        this.mailer = mailer;
        this.clock = clock;
    }

    void sendCode(HttpSession session, String email) {
        synchronized (WebUtils.getSessionMutex(session)) {
            Instant now = clock.instant();
            if (session.getAttribute(NEXT_SEND) instanceof Instant nextSend && now.isBefore(nextSend)) {
                throw new SendLimitException("Vui lòng chờ 60 giây trước khi yêu cầu gửi lại mã.");
            }
            String addressKey = email.toLowerCase(Locale.ROOT);
            Instant nextSend = reserveSend(addressKey, now);
            session.setAttribute(NEXT_SEND, nextSend);
            String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
            mailer.send(email, code);
            session.setAttribute(CHALLENGE,
                    new Challenge(addressKey, code, clock.instant().plus(CODE_LIFETIME), MAX_ATTEMPTS));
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
        if (code == null || !code.matches("[0-9]{6}")) {
            throw new IllegalArgumentException("Mã xác nhận phải gồm đúng 6 chữ số.");
        }
        if (!(session.getAttribute(CHALLENGE) instanceof Challenge challenge)
                || !challenge.address().equals(email.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Hãy yêu cầu mã xác nhận cho email này trước khi đăng ký.");
        }
        if (!clock.instant().isBefore(challenge.expiresAt())) {
            clearCode(session);
            throw new IllegalArgumentException("Mã xác nhận đã hết hạn. Hãy yêu cầu mã mới.");
        }
        if (!challenge.code().equals(code)) {
            int remaining = challenge.attemptsLeft() - 1;
            if (remaining == 0) {
                clearCode(session);
                throw new IllegalArgumentException("Đã nhập sai mã 5 lần. Hãy yêu cầu mã mới.");
            }
            session.setAttribute(CHALLENGE,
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
