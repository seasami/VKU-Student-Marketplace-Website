package com.studentmarketplace.models;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class PaymentDetail {
    private Long paymentId;
    private Long orderId;
    private Long paymentCodeId;
    private BigDecimal amount;
    private Long feeRuleId;
    private BigDecimal feeRateSnapshot;
    private BigDecimal feeAmount;
    private BigDecimal sellerNetAmount;
    private String status;
    private LocalDateTime confirmedAt;

    public PaymentDetail(Long paymentId, Long orderId, Long paymentCodeId, BigDecimal amount, Long feeRuleId, BigDecimal feeRateSnapshot, BigDecimal feeAmount, BigDecimal sellerNetAmount, String status, LocalDateTime confirmedAt) {
        this.paymentId = paymentId;
        this.orderId = orderId;
        this.paymentCodeId = paymentCodeId;
        this.amount = amount;
        this.feeRuleId = feeRuleId;
        this.feeRateSnapshot = feeRateSnapshot;
        this.feeAmount = feeAmount;
        this.sellerNetAmount = sellerNetAmount;
        this.status = status;
        this.confirmedAt = confirmedAt;
    }

    public PaymentDetail(Long orderId, Long paymentCodeId, BigDecimal amount, Long feeRuleId, BigDecimal feeRateSnapshot, BigDecimal feeAmount, BigDecimal sellerNetAmount) {
        this.orderId = orderId;
        this.paymentCodeId = paymentCodeId;
        this.amount = amount;
        this.feeRuleId = feeRuleId;
        this.feeRateSnapshot = feeRateSnapshot;
        this.feeAmount = feeAmount;
        this.sellerNetAmount = sellerNetAmount;
        this.status = "PAID";
    }

    public Long getPaymentId() {
        return paymentId;
    }

    public Long getOrderId() {
        return orderId;
    }

    public void setOrderId(Long orderId) {
        this.orderId = orderId;
    }

    public Long getPaymentCodeId() {
        return paymentCodeId;
    }

    public void setPaymentCodeId(Long paymentCodeId) {
        this.paymentCodeId = paymentCodeId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public Long getFeeRuleId() {
        return feeRuleId;
    }

    public void setFeeRuleId(Long feeRuleId) {
        this.feeRuleId = feeRuleId;
    }

    public BigDecimal getFeeRateSnapshot() {
        return feeRateSnapshot;
    }

    public void setFeeRateSnapshot(BigDecimal feeRateSnapshot) {
        this.feeRateSnapshot = feeRateSnapshot;
    }

    public BigDecimal getFeeAmount() {
        return feeAmount;
    }

    public void setFeeAmount(BigDecimal feeAmount) {
        this.feeAmount = feeAmount;
    }

    public BigDecimal getSellerNetAmount() {
        return sellerNetAmount;
    }

    public void setSellerNetAmount(BigDecimal sellerNetAmount) {
        this.sellerNetAmount = sellerNetAmount;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getConfirmedAt() {
        return confirmedAt;
    }
}