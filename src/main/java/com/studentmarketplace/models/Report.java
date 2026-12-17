package com.studentmarketplace.models;

import java.time.LocalDateTime;

public class Report {
    private Long reportId;
    private Long reporterId;
    private String targetType;
    private Long targetProductId;
    private Long targetUserId;
    private Long targetMessageId;
    private Long targetReviewId;
    private String reason;
    private String details;
    private String status;
    private Long handledBy;
    private LocalDateTime handledAt;
    private String resolutionNote;
    private LocalDateTime createdAt;

    public Report() {
    }

    public Report(Long reportId, Long reporterId, String targetType, Long targetProductId, Long targetUserId, Long targetMessageId, Long targetReviewId, String reason, String details, String status, Long handledBy, LocalDateTime handledAt, String resolutionNote, LocalDateTime createdAt) {
        this.reportId = reportId;
        this.reporterId = reporterId;
        this.targetType = targetType;
        this.targetProductId = targetProductId;
        this.targetUserId = targetUserId;
        this.targetMessageId = targetMessageId;
        this.targetReviewId = targetReviewId;
        this.reason = reason;
        this.details = details;
        this.status = status;
        this.handledBy = handledBy;
        this.handledAt = handledAt;
        this.resolutionNote = resolutionNote;
        this.createdAt = createdAt;
    }

    public static Report forProduct(Long reporterId, Long targetProductId, String reason, String details) {
        Report report = new Report();
        report.reporterId = reporterId;
        report.targetType = "PRODUCT";
        report.targetProductId = targetProductId;
        report.reason = reason;
        report.details = details;
        report.status = "PENDING";
        return report;
    }

    public static Report forUser(Long reporterId, Long targetUserId, String reason, String details) {
        Report report = new Report();
        report.reporterId = reporterId;
        report.targetType = "USER";
        report.targetUserId = targetUserId;
        report.reason = reason;
        report.details = details;
        report.status = "PENDING";
        return report;
    }

    public static Report forMessage(Long reporterId, Long targetMessageId, String reason, String details) {
        Report report = new Report();
        report.reporterId = reporterId;
        report.targetType = "MESSAGE";
        report.targetMessageId = targetMessageId;
        report.reason = reason;
        report.details = details;
        report.status = "PENDING";
        return report;
    }

    public static Report forReview(Long reporterId, Long targetReviewId, String reason, String details) {
        Report report = new Report();
        report.reporterId = reporterId;
        report.targetType = "REVIEW";
        report.targetReviewId = targetReviewId;
        report.reason = reason;
        report.details = details;
        report.status = "PENDING";
        return report;
    }

    public Long getReportId() {
        return reportId;
    }

    public Long getReporterId() {
        return reporterId;
    }

    public void setReporterId(Long reporterId) {
        this.reporterId = reporterId;
    }

    public String getTargetType() {
        return targetType;
    }

    public void setTargetType(String targetType) {
        this.targetType = targetType;
    }

    public Long getTargetProductId() {
        return targetProductId;
    }

    public void setTargetProductId(Long targetProductId) {
        this.targetProductId = targetProductId;
    }

    public Long getTargetUserId() {
        return targetUserId;
    }

    public void setTargetUserId(Long targetUserId) {
        this.targetUserId = targetUserId;
    }

    public Long getTargetMessageId() {
        return targetMessageId;
    }

    public void setTargetMessageId(Long targetMessageId) {
        this.targetMessageId = targetMessageId;
    }

    public Long getTargetReviewId() {
        return targetReviewId;
    }

    public void setTargetReviewId(Long targetReviewId) {
        this.targetReviewId = targetReviewId;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Long getHandledBy() {
        return handledBy;
    }

    public void setHandledBy(Long handledBy) {
        this.handledBy = handledBy;
    }

    public LocalDateTime getHandledAt() {
        return handledAt;
    }

    public void setHandledAt(LocalDateTime handledAt) {
        this.handledAt = handledAt;
    }

    public String getResolutionNote() {
        return resolutionNote;
    }

    public void setResolutionNote(String resolutionNote) {
        this.resolutionNote = resolutionNote;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}