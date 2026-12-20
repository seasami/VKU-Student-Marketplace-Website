package com.studentmarketplace.services;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.studentmarketplace.models.User;
import com.studentmarketplace.repositories.LoginAttemptRepository;
import com.studentmarketplace.repositories.LoginAttemptRepository.Counter;
import com.studentmarketplace.utilities.JdbcUtil;
import com.studentmarketplace.utilities.PasswordUtil;

@Service
public class LoginAttemptService {
    private final LoginAttemptRepository attempts = new LoginAttemptRepository();
    private final int ipLimit, accountLimit, window, block;

    public LoginAttemptService(@Value("${marketplace.login.ip-limit}") int ipLimit,
                               @Value("${marketplace.login.account-limit}") int accountLimit,
                               @Value("${marketplace.login.window-seconds}") int window,
                               @Value("${marketplace.login.block-seconds}") int block) {
        if (Math.min(Math.min(ipLimit, accountLimit), Math.min(window, block)) < 1) {
            throw new IllegalArgumentException("marketplace.login");
        }
        this.ipLimit = ipLimit;
        this.accountLimit = accountLimit;
        this.window = window;
        this.block = block;
    }

    public record Result(boolean valid, long retryAfter) {}

    public Result verify(String address, User user, String password) throws SQLException {
        return JdbcUtil.inTransaction(connection -> {
            // Lock in the same order on every replica, including during password verification.
            Counter ip = attempts.lock(connection, "ip:" + address);
            Counter account = user == null ? null : attempts.lock(connection, "user:" + user.getUserId());
            LocalDateTime now = JdbcUtil.currentDatabaseTime(connection);
            long delay = Math.max(waitSeconds(ip, now), waitSeconds(account, now));
            if (delay > 0) return new Result(false, delay);
            if (user != null && PasswordUtil.verifyPassword(password, user.getPasswordHash())) {
                if ("ACTIVE".equals(user.getStatus())) attempts.clear(connection, account);
                return new Result(true, 0);
            }
            attempts.fail(connection, ip, now, window, ipLimit, block);
            if (account != null) attempts.fail(connection, account, now, window, accountLimit, block);
            return new Result(false, 0);
        });
    }

    private static long waitSeconds(Counter counter, LocalDateTime now) {
        return counter == null || counter.until() == null ? 0 : Math.max(0, ChronoUnit.SECONDS.between(now, counter.until()));
    }
}
