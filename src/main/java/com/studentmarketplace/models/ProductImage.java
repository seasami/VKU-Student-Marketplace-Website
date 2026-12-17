package com.studentmarketplace.models;

import java.time.LocalDateTime;

public class ProductImage {
    private Long imageId;
    private Long productId;
    private String storagePath;
    private String altText;
    private Integer sortOrder;
    private LocalDateTime createdAt;

    public ProductImage(Long imageId, Long productId, String storagePath, String altText, Integer sortOrder, LocalDateTime createdAt) {
        this.imageId = imageId;
        this.productId = productId;
        this.storagePath = storagePath;
        this.altText = altText;
        this.sortOrder = sortOrder;
        this.createdAt = createdAt;
    }

    public ProductImage(Long productId, String storagePath, String altText, Integer sortOrder) {
        this.productId = productId;
        this.storagePath = storagePath;
        this.altText = altText;
        this.sortOrder = sortOrder;
    }

    public Long getImageId() {
        return imageId;
    }

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
    }

    public String getStoragePath() {
        return storagePath;
    }

    public void setStoragePath(String storagePath) {
        this.storagePath = storagePath;
    }

    public String getAltText() {
        return altText;
    }

    public void setAltText(String altText) {
        this.altText = altText;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}