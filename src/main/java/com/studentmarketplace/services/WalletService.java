package com.studentmarketplace.services;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import com.studentmarketplace.models.MarketOrder;
import com.studentmarketplace.models.WalletTransaction;
import com.studentmarketplace.models.WithdrawalRequest;
import com.studentmarketplace.repositories.PaymentDetailRepository;
import com.studentmarketplace.repositories.WalletTransactionRepository;
import com.studentmarketplace.repositories.WalletTransactionRepository.Balance;
import com.studentmarketplace.repositories.WithdrawalRequestRepository;
import com.studentmarketplace.utilities.JdbcUtil;
import com.studentmarketplace.utilities.ValidationUtil;

@Service
public class WalletService {
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999.99");
    private final WalletTransactionRepository ledger = new WalletTransactionRepository();
    private final WithdrawalRequestRepository withdrawals = new WithdrawalRequestRepository();
    private final PaymentDetailRepository payments = new PaymentDetailRepository();

    public record Entry(String id, String type, BigDecimal amount, String note, LocalDateTime createdAt) {}
    public record Withdrawal(String id, String sellerId, BigDecimal amount, String status, String sellerNote,
                             String adminNote, LocalDateTime requestedAt) {}
    public record Summary(Balance balance, List<Entry> entries, List<Withdrawal> withdrawals) {}
    public record Input(BigDecimal amount, String note) {}

    void creditCompletedOrder(Connection connection, MarketOrder order) throws SQLException {
        var payment = payments.findByOrderId(connection, order.getOrderId()).orElse(null);
        if (payment == null || !"PAID".equals(payment.getStatus()) || payment.getSellerNetAmount().signum() == 0) return;
        ledger.lockSeller(connection, order.getSellerId());
        if (ledger.hasSaleCredit(connection, order.getOrderId())) return;
        ledger.insert(connection, new WalletTransaction(order.getSellerId(), order.getOrderId(), null,
                "SALE_CREDIT", payment.getSellerNetAmount(), "Giao dịch mô phỏng hoàn tất"));
    }

    public Summary summary(Long seller) throws SQLException {
        return JdbcUtil.inTransaction(connection -> {
            Balance balance = ledger.balance(connection, seller);
            var entries = ledger.findBySellerId(connection, seller).stream()
                    .map(row -> new Entry(row.getWalletTransactionId().toString(), row.getTransactionType(),
                            row.getAmount(), row.getNote(), row.getCreatedAt())).toList();
            var requests = withdrawals.findBySellerId(connection, seller).stream().map(WalletService::view).toList();
            return new Summary(balance, entries, requests);
        });
    }

    public List<Withdrawal> requests(String status) throws SQLException {
        if (status != null) ValidationUtil.oneOf(status, "Trạng thái", "PENDING", "APPROVED", "REJECTED", "CANCELLED");
        return withdrawals.findByStatus(status).stream().map(WalletService::view).toList();
    }

    public Long requestWithdrawal(Long seller, Input input) throws SQLException {
        BigDecimal amount = input.amount();
        if (amount == null || amount.signum() <= 0 || amount.compareTo(MAX_AMOUNT) > 0
                || amount.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Số tiền yêu cầu phải hợp lệ, lớn hơn 0 và có tối đa 2 chữ số thập phân.");
        }
        String note = optionalNote(input.note(), "Ghi chú của người bán");
        return JdbcUtil.inTransaction(connection -> {
            ledger.lockSeller(connection, seller);
            if (ledger.balance(connection, seller).available().compareTo(amount) < 0) {
                throw new IllegalStateException("Số dư mô phỏng khả dụng không đủ.");
            }
            Long id = withdrawals.insert(connection, new WithdrawalRequest(seller, amount, note));
            record(connection, seller, id, "WITHDRAWAL_HOLD", amount, "Giữ số tiền yêu cầu");
            return id;
        });
    }

    public void cancel(Long seller, Long id) throws SQLException {
        var withdrawal = find(id);
        if (!seller.equals(withdrawal.getSellerId())) throw notFound();
        JdbcUtil.inTransaction(connection -> {
            ledger.lockSeller(connection, seller);
            requirePending(withdrawals.cancel(connection, id, seller));
            releaseIfHeld(connection, withdrawal, "Người bán hủy yêu cầu");
            return null;
        });
    }

    public void process(Long admin, Long id, String action, String rawNote) throws SQLException {
        ValidationUtil.oneOf(action, "Thao tác", "APPROVE", "REJECT");
        String note = optionalNote(rawNote, "Ghi chú xử lý");
        if ("REJECT".equals(action)) ValidationUtil.requireText(note, "Lý do từ chối", 500);
        var withdrawal = find(id);
        Long seller = withdrawal.getSellerId();
        JdbcUtil.inTransaction(connection -> {
            ledger.lockSeller(connection, seller);
            if ("APPROVE".equals(action)) {
                if (!ledger.hasWithdrawalHold(connection, id)) {
                    throw new IllegalStateException("Yêu cầu chưa có khoản tiền giữ và không thể duyệt.");
                }
                requirePending(withdrawals.approve(connection, admin, note, id));
                record(connection, seller, id, "WITHDRAWAL_PAID", withdrawal.getAmount(), "Đã rút mô phỏng");
            } else {
                requirePending(withdrawals.reject(connection, admin, note, id));
                releaseIfHeld(connection, withdrawal, "Quản trị viên từ chối");
            }
            com.studentmarketplace.repositories.AdminRepositorySql.audit(connection,admin,"WITHDRAWAL_" + action,id,
                    withdrawal.getAmount() + " · " + (note == null ? "" : note));
            return null;
        });
    }

    private WithdrawalRequest find(Long id) throws SQLException {
        return withdrawals.findById(id).orElseThrow(WalletService::notFound);
    }

    private static AdministrationService.ItemNotFoundException notFound() {
        return new AdministrationService.ItemNotFoundException("Không tìm thấy yêu cầu rút tiền.");
    }

    private static void requirePending(int changed) {
        if (changed != 1) throw new IllegalStateException("Yêu cầu rút tiền đã được xử lý.");
    }

    private void record(Connection connection, Long seller, Long withdrawal, String type, BigDecimal amount, String note)
            throws SQLException {
        ledger.insert(connection, new WalletTransaction(seller, null, withdrawal, type, amount, note));
    }

    private void releaseIfHeld(Connection connection, WithdrawalRequest withdrawal, String note) throws SQLException {
        if (ledger.hasWithdrawalHold(connection, withdrawal.getWithdrawalId())) {
            record(connection, withdrawal.getSellerId(), withdrawal.getWithdrawalId(), "WITHDRAWAL_RELEASE",
                    withdrawal.getAmount(), note);
        }
    }

    private static String optionalNote(String input, String label) {
        if (input == null || input.isBlank()) return null;
        String value = input.strip();
        ValidationUtil.requireText(value, label, 500);
        return value;
    }

    private static Withdrawal view(WithdrawalRequest request) {
        return new Withdrawal(request.getWithdrawalId().toString(), request.getSellerId().toString(), request.getAmount(),
                request.getStatus(), request.getSellerNote(), request.getAdminNote(), request.getRequestedAt());
    }
}
