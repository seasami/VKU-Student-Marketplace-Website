package com.studentmarketplace.models;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class PaymentCode {
    private Long paymentCodeId;
    private Long orderId;
    private String codeHash;
    private BigDecimal amount;
    private String status;
    private LocalDateTime expiresAt;
    private LocalDateTime usedAt;
    private LocalDateTime createdAt;

    public PaymentCode(Long paymentCodeId, Long orderId, String codeHash, BigDecimal amount, String status, LocalDateTime expiresAt, LocalDateTime usedAt, LocalDateTime createdAt) {
        this.paymentCodeId = paymentCodeId;
        this.orderId = orderId;
        this.codeHash = codeHash;
        this.amount = amount;
        this.status = status;
        this.expiresAt = expiresAt;
        this.usedAt = usedAt;
        this.createdAt = createdAt;
    }

    public PaymentCode(Long orderId, String codeHash, BigDecimal amount, LocalDateTime expiresAt) {
        this.orderId = orderId;
        this.codeHash = codeHash;
        this.amount = amount;
        this.expiresAt = expiresAt;
        this.status = "PENDING";
    }

    public Long getPaymentCodeId() {
        return paymentCodeId;
    }

    public Long getOrderId() {
        return orderId;
    }

    public void setOrderId(Long orderId) {
        this.orderId = orderId;
    }

    public String getCodeHash() {
        return codeHash;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public LocalDateTime getUsedAt() {
        return usedAt;
    }

    public void setUsedAt(LocalDateTime usedAt) {
        this.usedAt = usedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}