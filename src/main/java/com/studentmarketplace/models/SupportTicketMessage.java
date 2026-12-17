package com.studentmarketplace.models;

import java.time.LocalDateTime;

public class SupportTicketMessage {
    private Long messageId;
    private Long ticketId;
    private Long senderId;
    private String body;
    private LocalDateTime sentAt;
    private LocalDateTime readAt;

    public SupportTicketMessage(Long messageId, Long ticketId, Long senderId, String body, LocalDateTime sentAt, LocalDateTime readAt) {
        this.messageId = messageId;
        this.ticketId = ticketId;
        this.senderId = senderId;
        this.body = body;
        this.sentAt = sentAt;
        this.readAt = readAt;
    }

    public SupportTicketMessage(Long ticketId, Long senderId, String body) {
        this.ticketId = ticketId;
        this.senderId = senderId;
        this.body = body;
    }

    public Long getMessageId() {
        return messageId;
    }

    public Long getTicketId() {
        return ticketId;
    }

    public void setTicketId(Long ticketId) {
        this.ticketId = ticketId;
    }

    public Long getSenderId() {
        return senderId;
    }

    public void setSenderId(Long senderId) {
        this.senderId = senderId;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public LocalDateTime getSentAt() {
        return sentAt;
    }

    public LocalDateTime getReadAt() {
        return readAt;
    }

    public void setReadAt(LocalDateTime readAt) {
        this.readAt = readAt;
    }
}