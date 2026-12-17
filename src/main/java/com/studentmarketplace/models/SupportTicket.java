package com.studentmarketplace.models;

import java.time.LocalDateTime;

public class SupportTicket {
    private Long ticketId;
    private Long requesterId;
    private Long assignedAdminId;
    private String subject;
    private String description;
    private String priority;
    private String status;
    private String resolutionNote;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime resolvedAt;

    public SupportTicket(Long ticketId, Long requesterId, Long assignedAdminId, String subject, String description, String priority, String status, String resolutionNote, LocalDateTime createdAt, LocalDateTime updatedAt, LocalDateTime resolvedAt) {
        this.ticketId = ticketId;
        this.requesterId = requesterId;
        this.assignedAdminId = assignedAdminId;
        this.subject = subject;
        this.description = description;
        this.priority = priority;
        this.status = status;
        this.resolutionNote = resolutionNote;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.resolvedAt = resolvedAt;
    }

    public SupportTicket(Long requesterId, String subject, String description) {
        this.requesterId = requesterId;
        this.subject = subject;
        this.description = description;
        this.priority = "NORMAL";
        this.status = "OPEN";
    }

    public Long getTicketId() {
        return ticketId;
    }

    public Long getRequesterId() {
        return requesterId;
    }

    public void setRequesterId(Long requesterId) {
        this.requesterId = requesterId;
    }

    public Long getAssignedAdminId() {
        return assignedAdminId;
    }

    public void setAssignedAdminId(Long assignedAdminId) {
        this.assignedAdminId = assignedAdminId;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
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

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(LocalDateTime resolvedAt) {
        this.resolvedAt = resolvedAt;
    }
}