package com.studentmarketplace.models;

import java.time.LocalDateTime;

public class Message {
    private Long messageId;
    private Long conversationId;
    private Long buyerId;
    private Long sellerId;
    private Long senderId;
    private String body;
    private boolean hasImage;

    public boolean hasImage() { return hasImage; }
    public void setHasImage(boolean value) { hasImage = value; }
    private LocalDateTime sentAt;
    private LocalDateTime readAt;

    public Message(Long messageId, Long conversationId, Long buyerId, Long sellerId, Long senderId, String body, LocalDateTime sendAt, LocalDateTime readAt) {
        this.messageId = messageId;
        this.conversationId = conversationId;
        this.buyerId = buyerId;
        this.sellerId = sellerId;
        this.senderId = senderId;
        this.body = body;
        this.sentAt = sendAt;
        this.readAt = readAt;
    }

    public Message(Long conversationId, Long buyerId, Long sellerId, Long senderId, String body) {
        this.conversationId = conversationId;
        this.buyerId = buyerId;
        this.sellerId = sellerId;
        this.senderId = senderId;
        this.body = body;
    }

    public Long getMessageId() {
        return messageId;
    }

    public Long getConversationId() {
        return conversationId;
    }

    public void setConversationId(Long conversationId) {
        this.conversationId = conversationId;
    }

    public Long getBuyerId() {
        return buyerId;
    }

    public void setBuyerId(Long buyerId) {
        this.buyerId = buyerId;
    }

    public Long getSellerId() {
        return sellerId;
    }

    public void setSellerId(Long sellerId) {
        this.sellerId = sellerId;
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