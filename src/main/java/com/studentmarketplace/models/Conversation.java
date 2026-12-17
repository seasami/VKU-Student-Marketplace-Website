package com.studentmarketplace.models;

import java.time.LocalDateTime;

public class Conversation {
    private Long conversationId;
    private Long productId;
    private Long buyerId;
    private Long sellerId;
    private Long orderId;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Conversation(Long conversationId, Long productId, Long buyerId, Long sellerId, Long orderId, String status, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.conversationId = conversationId;
        this.productId = productId;
        this.buyerId = buyerId;
        this.sellerId = sellerId;
        this.orderId = orderId;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public Conversation(Long productId, Long buyerId, Long sellerId, Long orderId) {
        this.productId = productId;
        this.buyerId = buyerId;
        this.sellerId = sellerId;
        this.orderId = orderId;
        this.status = "OPEN";
    }

    public Long getConversationId() {
        return conversationId;
    }

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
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

    public Long getOrderId() {
        return orderId;
    }

    public void setOrderId(Long orderId) {
        this.orderId = orderId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}