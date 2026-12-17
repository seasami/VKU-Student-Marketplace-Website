package com.studentmarketplace.models;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class WithdrawalRequest {
    private Long withdrawalId;
    private Long sellerId;
    private BigDecimal amount;
    private String status;
    private LocalDateTime requestedAt;
    private LocalDateTime processedAt;
    private Long processedBy;
    private String sellerNote;
    private String adminNote;

    public WithdrawalRequest(Long withdrawalId, Long sellerId, BigDecimal amount, String status, LocalDateTime requestedAt, LocalDateTime processedAt, Long processedBy, String sellerNote, String adminNote) {
        this.withdrawalId = withdrawalId;
        this.sellerId = sellerId;
        this.amount = amount;
        this.status = status;
        this.requestedAt = requestedAt;
        this.processedAt = processedAt;
        this.processedBy = processedBy;
        this.sellerNote = sellerNote;
        this.adminNote = adminNote;
    }

    public WithdrawalRequest(Long sellerId, BigDecimal amount, String sellerNote) {
        this.sellerId = sellerId;
        this.amount = amount;
        this.sellerNote = sellerNote;
        this.status = "PENDING";
    }

    public Long getWithdrawalId() {
        return withdrawalId;
    }

    public Long getSellerId() {
        return sellerId;
    }

    public void setSellerId(Long sellerId) {
        this.sellerId = sellerId;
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

    public LocalDateTime getRequestedAt() {
        return requestedAt;
    }

    public LocalDateTime getProcessedAt() {
        return processedAt;
    }

    public void setProcessedAt(LocalDateTime processedAt) {
        this.processedAt = processedAt;
    }

    public Long getProcessedBy() {
        return processedBy;
    }

    public void setProcessedBy(Long processedBy) {
        this.processedBy = processedBy;
    }

    public String getSellerNote() {
        return sellerNote;
    }

    public void setSellerNote(String sellerNote) {
        this.sellerNote = sellerNote;
    }

    public String getAdminNote() {
        return adminNote;
    }

    public void setAdminNote(String adminNote) {
        this.adminNote = adminNote;
    }
}