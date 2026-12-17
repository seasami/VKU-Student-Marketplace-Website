package com.studentmarketplace.models;

import java.time.LocalDateTime;

public class Category {
    private Long categoryId;
    private Long parentCategoryId;
    private String categoryName;
    private String description;
    private String status;
    private LocalDateTime createdAt;

    public Category(Long categoryId, Long parentCategoryId, String categoryName, String description, String status, LocalDateTime createdAt) {
        this.categoryId = categoryId;
        this.parentCategoryId = parentCategoryId;
        this.categoryName = categoryName;
        this.description = description;
        this.status = status;
        this.createdAt = createdAt;
    }

    public Category(Long parentCategoryId, String categoryName, String description) {
        this.parentCategoryId = parentCategoryId;
        this.categoryName = categoryName;
        this.description = description;
        this.status = "ACTIVE";
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public Long getParentCategoryId() {
        return parentCategoryId;
    }

    public void setParentCategoryId(Long parentCategoryId) {
        this.parentCategoryId = parentCategoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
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
}