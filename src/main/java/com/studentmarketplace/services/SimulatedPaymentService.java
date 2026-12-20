package com.studentmarketplace.services;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import static com.studentmarketplace.repositories.AdminRepositorySql.audit;
import static com.studentmarketplace.utilities.JdbcUtil.inTransaction;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.studentmarketplace.models.MarketOrder;
import com.studentmarketplace.models.PaymentCode;
import com.studentmarketplace.models.PaymentDetail;
import com.studentmarketplace.models.PlatformFeeRule;
import com.studentmarketplace.repositories.PaymentCodeRepository;
import com.studentmarketplace.repositories.PaymentDetailRepository;
import com.studentmarketplace.repositories.PlatformFeeRuleRepository;
import com.studentmarketplace.utilities.JdbcUtil;
import com.studentmarketplace.utilities.ValidationUtil;

@Service
public class SimulatedPaymentService {
    private final SecureRandom random = new SecureRandom();
    private final SecretKey key;
    private final PaymentCodeRepository codes = new PaymentCodeRepository();
    private final PaymentDetailRepository payments = new PaymentDetailRepository();
    private final PlatformFeeRuleRepository fees = new PlatformFeeRuleRepository();

    public SimulatedPaymentService(@Value("${MARKETPLACE_PAYMENT_KEY:}") String secret) {
        byte[] keyBytes = secret.isBlank() ? random.generateSeed(32) : secret.getBytes(StandardCharsets.UTF_8);
        key = new SecretKeySpec(keyBytes, "HmacSHA256");
    }

    public record IssuedCode(String code, LocalDateTime expiresAt) {}
    public record PaymentView(BigDecimal amount, BigDecimal feeAmount, BigDecimal sellerNetAmount, String status) {}
    public record FeeInput(BigDecimal rate, LocalDateTime effectiveFrom, LocalDateTime effectiveTo) {}
    public record FeeView(String id, BigDecimal rate, LocalDateTime effectiveFrom, LocalDateTime effectiveTo, boolean active) {}

    static LocalDateTime requireTimeRemaining(Connection connection, MarketOrder order) throws SQLException {
        LocalDateTime now = JdbcUtil.currentDatabaseTime(connection);
        if (order.getPaymentDueAt() == null || !now.isBefore(order.getPaymentDueAt())) {
            throw new IllegalStateException("Đơn không còn hạn thanh toán hợp lệ.");
        }
        return now;
    }

    IssuedCode issue(Connection connection, MarketOrder order) throws SQLException {
        requirePendingTransfer(order);
        codes.invalidatePending(connection, order.getOrderId());
        byte[] bytes = new byte[18];
        random.nextBytes(bytes);
        String code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        LocalDateTime expiry = requireTimeRemaining(connection, order).plusMinutes(10);
        if (expiry.isAfter(order.getPaymentDueAt())) expiry = order.getPaymentDueAt();
        codes.insert(connection, new PaymentCode(order.getOrderId(), hash(code), order.getItemAmount(), expiry));
        return new IssuedCode(code, expiry);
    }

    void confirm(Connection connection, MarketOrder order, String code) throws SQLException {
        requirePendingTransfer(order);
        ValidationUtil.requireText(code, "Mã thanh toán mô phỏng", 64);
        var pending = codes.findByCodeHash(connection, hash(code.strip()))
                .filter(saved -> order.getOrderId().equals(saved.getOrderId())).orElse(null);
        if (pending == null || codes.markAsUsed(connection, pending.getPaymentCodeId()) != 1) {
            throw new IllegalArgumentException("Mã thanh toán không hợp lệ hoặc đã hết hiệu lực.");
        }
        var fee = fees.findActiveAt(connection, JdbcUtil.currentDatabaseTime(connection)).orElse(null);
        BigDecimal rate = fee == null ? BigDecimal.ZERO : fee.getFeeRate();
        BigDecimal amount = order.getItemAmount();
        BigDecimal feeAmount = amount.multiply(rate).setScale(2, RoundingMode.HALF_UP);
        payments.insert(connection, new PaymentDetail(order.getOrderId(), pending.getPaymentCodeId(), amount,
                fee == null ? null : fee.getFeeRuleId(), rate, feeAmount, amount.subtract(feeAmount)));
    }

    void invalidate(Connection connection, Long orderId) throws SQLException {
        codes.invalidatePending(connection, orderId);
    }

    PaymentView detail(Long orderId) throws SQLException {
        return payments.findByOrderId(orderId).map(payment -> new PaymentView(payment.getAmount(),
                payment.getFeeAmount(), payment.getSellerNetAmount(), payment.getStatus())).orElse(null);
    }

    public List<FeeView> fees() throws SQLException {
        return fees.all().stream().map(fee -> new FeeView(fee.getFeeRuleId().toString(), fee.getFeeRate(),
                fee.getEffectiveFrom(), fee.getEffectiveTo(), fee.getActive())).toList();
    }

    public Long addFee(Long actor, FeeInput input) throws SQLException {
        var rate = input.rate();
        if (rate == null || rate.signum() < 0 || rate.compareTo(BigDecimal.ONE) > 0 || rate.stripTrailingZeros().scale() > 6) {
            throw new IllegalArgumentException("Tỷ lệ phí phải từ 0 đến 1 với tối đa 6 chữ số thập phân.");
        }
        LocalDateTime from = input.effectiveFrom();
        if (from == null) from = JdbcUtil.inTransaction(JdbcUtil::currentDatabaseTime);
        LocalDateTime to = input.effectiveTo();
        if (to != null && !to.isAfter(from)) {
            throw new IllegalArgumentException("Thời hạn kết thúc phải sau thời điểm bắt đầu.");
        }
        var rule = new PlatformFeeRule(rate, from, to);
        return inTransaction(c -> {
            Long id = fees.insert(c,rule);
            audit(c,actor,"FEE_CREATE",id,"Tỷ lệ " + rate);
            return id;
        });
    }

    public void deactivateFee(Long actor, Long id) throws SQLException {
        inTransaction(c -> {
            if (fees.deactivate(c,id) == 0) throw new IllegalStateException("Quy tắc phí đã ngừng áp dụng hoặc không tồn tại.");
            audit(c,actor,"FEE_DISABLE",id,"Ngừng áp dụng");
            return null;
        });
    }

    private static void requirePendingTransfer(MarketOrder order) {
        if (!"BANK_TRANSFER".equals(order.getPaymentMethod()) || !"PENDING_PAYMENT".equals(order.getStatus())) {
            throw new IllegalStateException("Đơn hiện không chờ thanh toán chuyển khoản mô phỏng.");
        }
    }

    private String hash(String code) {
        return PaymentService.hashPaymentCode(code, key);
    }
}
