package com.studentmarketplace.models;

import java.time.LocalDateTime;

public class ProductDetail {
    private Long productId;
    private String brand;
    private String model;
    private String specifications;
    private String conditionNotes;
    private Integer purchaseYear;
    private String meetUpArea;
    private LocalDateTime updatedAt;

    public ProductDetail(Long productId, String brand, String model, String specifications, String conditionNotes, Integer purchaseYear, String meetUpArea, LocalDateTime updatedAt) {
        this.productId = productId;
        this.brand = brand;
        this.model = model;
        this.specifications = specifications;
        this.conditionNotes = conditionNotes;
        this.purchaseYear = purchaseYear;
        this.meetUpArea = meetUpArea;
        this.updatedAt = updatedAt;
    }

    public ProductDetail(Long productId, String brand, String model, String specifications, String conditionNotes, Integer purchaseYear, String meetUpArea) {
        this.productId = productId;
        this.brand = brand;
        this.model = model;
        this.specifications = specifications;
        this.conditionNotes = conditionNotes;
        this.purchaseYear = purchaseYear;
        this.meetUpArea = meetUpArea;
    }

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
    }

    public String getBrand() {
        return brand;
    }

    public void setBrand(String brand) {
        this.brand = brand;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public String getSpecifications() {
        return specifications;
    }

    public void setSpecifications(String specifications) {
        this.specifications = specifications;
    }

    public String getConditionNotes() {
        return conditionNotes;
    }

    public void setConditionNotes(String conditionNotes) {
        this.conditionNotes = conditionNotes;
    }

    public Integer getPurchaseYear() {
        return purchaseYear;
    }

    public void setPurchaseYear(Integer purchaseYear) {
        this.purchaseYear = purchaseYear;
    }

    public String getMeetUpArea() {
        return meetUpArea;
    }

    public void setMeetUpArea(String meetUpArea) {
        this.meetUpArea = meetUpArea;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}