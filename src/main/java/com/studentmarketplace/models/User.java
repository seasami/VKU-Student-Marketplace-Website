package com.studentmarketplace.models;

import java.time.LocalDateTime;

import com.studentmarketplace.utilities.PasswordUtil;

public class User {
    private Long userId;
    private String username;
    private String email;
    private String passwordHash;
    private String role;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private long sessionVersion;

    public User(Long userId, String username, String email, String passwordHash, String role, String status, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this(userId, username, email, passwordHash, role, status, createdAt, updatedAt, 0L);
    }

    public User(Long userId, String username, String email, String passwordHash, String role, String status,
                LocalDateTime createdAt, LocalDateTime updatedAt, long sessionVersion) {
        this.userId = userId;
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.sessionVersion = sessionVersion;
    }

    public User(String username, String email, String password, String role) {
        this.username = username;
        this.email = email;
        this.passwordHash = PasswordUtil.hashPassword(password);
        this.role = role;
        this.status = "ACTIVE";
    }

    public Long getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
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

    public long getSessionVersion() {
        return sessionVersion;
    }
}
