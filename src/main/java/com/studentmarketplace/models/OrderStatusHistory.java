package com.studentmarketplace.models;

import java.time.LocalDateTime;

public class OrderStatusHistory {
    private Long historyId;
    private Long orderId;
    private Long changedBy;
    private String oldStatus;
    private String newStatus;
    private String note;
    private LocalDateTime createdAt;

    public OrderStatusHistory(Long historyId, Long orderId, Long changedBy, String oldStatus, String newStatus, String note, LocalDateTime createdAt) {
        this.historyId = historyId;
        this.orderId = orderId;
        this.changedBy = changedBy;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.note = note;
        this.createdAt = createdAt;
    }

    public OrderStatusHistory(Long orderId, Long changedBy, String oldStatus, String newStatus, String note) {
        this.orderId = orderId;
        this.changedBy = changedBy;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.note = note;
    }

    public Long getHistoryId() {
        return historyId;
    }

    public Long getOrderId() {
        return orderId;
    }

    public void setOrderId(Long orderId) {
        this.orderId = orderId;
    }

    public Long getChangedBy() {
        return changedBy;
    }

    public void setChangedBy(Long changedBy) {
        this.changedBy = changedBy;
    }

    public String getOldStatus() {
        return oldStatus;
    }

    public void setOldStatus(String oldStatus) {
        this.oldStatus = oldStatus;
    }

    public String getNewStatus() {
        return newStatus;
    }

    public void setNewStatus(String newStatus) {
        this.newStatus = newStatus;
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