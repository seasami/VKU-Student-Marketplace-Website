package com.studentmarketplace.models;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class MarketOrder {
    private Long orderId;
    private Long productId;
    private Long buyerId;
    private Long sellerId;
    private String status;
    private String paymentMethod;
    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal itemAmount;
    private LocalDateTime acceptedAt;
    private LocalDateTime paymentDueAt;

    public LocalDateTime getPaymentDueAt() { return paymentDueAt; }
    private LocalDateTime paidAt;
    private LocalDateTime buyerConfirmedAt;
    private LocalDateTime sellerConfirmedAt;
    private LocalDateTime completedAt;
    private LocalDateTime cancelledAt;
    private String cancelReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public MarketOrder(Long orderId, Long productId, Long buyerId, Long sellerId, String status, String paymentMethod, Integer quantity, BigDecimal unitPrice, BigDecimal itemAmount, LocalDateTime acceptedAt, LocalDateTime paymentDueAt, LocalDateTime paidAt, LocalDateTime buyerConfirmedAt, LocalDateTime sellerConfirmedAt, LocalDateTime completedAt, LocalDateTime cancelledAt, String cancelReason, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.orderId = orderId;
        this.productId = productId;
        this.buyerId = buyerId;
        this.sellerId = sellerId;
        this.status = status;
        this.paymentMethod = paymentMethod;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.itemAmount = itemAmount;
        this.acceptedAt = acceptedAt;
        this.paymentDueAt = paymentDueAt;
        this.paidAt = paidAt;
        this.buyerConfirmedAt = buyerConfirmedAt;
        this.sellerConfirmedAt = sellerConfirmedAt;
        this.completedAt = completedAt;
        this.cancelledAt = cancelledAt;
        this.cancelReason = cancelReason;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public MarketOrder(Long productId, Long buyerId, Long sellerId, String paymentMethod, Integer quantity, BigDecimal unitPrice, BigDecimal itemAmount) {
        this.productId = productId;
        this.buyerId = buyerId;
        this.sellerId = sellerId;
        this.paymentMethod = paymentMethod;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.itemAmount = itemAmount;
        this.status = "PENDING_SELLER";
    }

    public Long getOrderId() {
        return orderId;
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

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    public BigDecimal getItemAmount() {
        return itemAmount;
    }

    public void setItemAmount(BigDecimal itemAmount) {
        this.itemAmount = itemAmount;
    }

    public LocalDateTime getAcceptedAt() {
        return acceptedAt;
    }

    public void setAcceptedAt(LocalDateTime acceptedAt) {
        this.acceptedAt = acceptedAt;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    public void setPaidAt(LocalDateTime paidAt) {
        this.paidAt = paidAt;
    }

    public LocalDateTime getBuyerConfirmedAt() {
        return buyerConfirmedAt;
    }

    public void setBuyerConfirmedAt(LocalDateTime buyerConfirmedAt) {
        this.buyerConfirmedAt = buyerConfirmedAt;
    }

    public LocalDateTime getSellerConfirmedAt() {
        return sellerConfirmedAt;
    }

    public void setSellerConfirmedAt(LocalDateTime sellerConfirmedAt) {
        this.sellerConfirmedAt = sellerConfirmedAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }

    public void setCancelledAt(LocalDateTime cancelledAt) {
        this.cancelledAt = cancelledAt;
    }

    public String getCancelReason() {
        return cancelReason;
    }

    public void setCancelReason(String cancelReason) {
        this.cancelReason = cancelReason;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}