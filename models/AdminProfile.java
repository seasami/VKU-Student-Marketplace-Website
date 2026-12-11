package models;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class AdminProfile {
    private Long userId;
    private String fullName;
    private String gender;
    private LocalDate dob;
    private String role;
    private String adminCode;
    private String department;
    private String phone;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public AdminProfile(Long userId, String fullName, String gender, LocalDate dob, String role, String adminCode, String department, String phone, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.userId = userId;
        this.fullName = fullName;
        this.gender = gender;
        this.dob = dob;
        this.role = role;
        this.adminCode = adminCode;
        this.department = department;
        this.phone = phone;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public AdminProfile(Long userId, String fullName, String gender, LocalDate dob, String adminCode, String department, String phone) {
        this.userId = userId;
        this.fullName = fullName;
        this.gender = gender;
        this.dob = dob;
        this.role = "admin";
        this.adminCode = adminCode;
        this.department = department;
        this.phone = phone;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public LocalDate getDob() {
        return dob;
    }

    public void setDob(LocalDate dob) {
        this.dob = dob;
    }

    public String getRole() {
        return role;
    }

    public String getAdminCode() {
        return adminCode;
    }

    public void setAdminCode(String adminCode) {
        this.adminCode = adminCode;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}