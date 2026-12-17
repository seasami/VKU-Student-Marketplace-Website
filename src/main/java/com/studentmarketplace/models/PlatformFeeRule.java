package com.studentmarketplace.models;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class PlatformFeeRule {
    private Long feeRuleId;
    private BigDecimal feeRate;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private Boolean active;
    private LocalDateTime createdAt;

    public PlatformFeeRule(Long feeRuleId, BigDecimal feeRate, LocalDateTime effectiveFrom,
                           LocalDateTime effectiveTo, Boolean active, LocalDateTime createdAt) {
        this.feeRuleId = feeRuleId;
        this.feeRate = feeRate;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
        this.active = active;
        this.createdAt = createdAt;
    }

    public PlatformFeeRule(BigDecimal feeRate, LocalDateTime effectiveFrom, LocalDateTime effectiveTo) {
        this.feeRate = feeRate;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
        this.active = true;
    }

    public Long getFeeRuleId() {
        return feeRuleId;
    }

    public BigDecimal getFeeRate() {
        return feeRate;
    }

    public void setFeeRate(BigDecimal feeRate) {
        this.feeRate = feeRate;
    }

    public LocalDateTime getEffectiveFrom() {
        return effectiveFrom;
    }

    public void setEffectiveFrom(LocalDateTime effectiveFrom) {
        this.effectiveFrom = effectiveFrom;
    }

    public LocalDateTime getEffectiveTo() {
        return effectiveTo;
    }

    public void setEffectiveTo(LocalDateTime effectiveTo) {
        this.effectiveTo = effectiveTo;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}