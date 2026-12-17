package com.studentmarketplace.models;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class WalletTransaction {
    private Long walletTransactionId;
    private Long sellerId;
    private Long orderId;
    private Long withdrawalId;
    private String transactionType;
    private BigDecimal amount;
    private String note;
    private LocalDateTime createdAt;

    public WalletTransaction(Long walletTransactionId, Long sellerId, Long orderId, Long withdrawalId, String transactionType, BigDecimal amount, String note, LocalDateTime createdAt) {
        this.walletTransactionId = walletTransactionId;
        this.sellerId = sellerId;
        this.orderId = orderId;
        this.withdrawalId = withdrawalId;
        this.transactionType = transactionType;
        this.amount = amount;
        this.note = note;
        this.createdAt = createdAt;
    }

    public WalletTransaction(Long sellerId, Long orderId, Long withdrawalId, String transactionType, BigDecimal amount, String note) {
        this.sellerId = sellerId;
        this.orderId = orderId;
        this.withdrawalId = withdrawalId;
        this.transactionType = transactionType;
        this.amount = amount;
        this.note = note;
    }

    public Long getWalletTransactionId() {
        return walletTransactionId;
    }

    public Long getSellerId() {
        return sellerId;
    }

    public void setSellerId(Long sellerId) {
        this.sellerId = sellerId;
    }

    public Long getOrderId() {
        return orderId;
    }

    public void setOrderId(Long orderId) {
        this.orderId = orderId;
    }

    public Long getWithdrawalId() {
        return withdrawalId;
    }

    public void setWithdrawalId(Long withdrawalId) {
        this.withdrawalId = withdrawalId;
    }

    public String getTransactionType() {
        return transactionType;
    }

    public void setTransactionType(String transactionType) {
        this.transactionType = transactionType;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}