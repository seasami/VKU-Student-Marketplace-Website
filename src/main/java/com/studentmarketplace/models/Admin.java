package com.studentmarketplace.models;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class Admin extends User {
    private String fullName;
    private String gender;
    private LocalDate dob;
    private String adminCode;
    private String department;
    private String phone;

    public Admin(Long userId, String username, String email, String passwordHash, String role, String status, LocalDateTime createdAt, LocalDateTime updatedAt,
                        String fullName, String gender, LocalDate dob, String adminCode, String department, String phone) {
        super(userId, username, email, passwordHash, role, status, createdAt, updatedAt);
        this.fullName = fullName;
        this.gender = gender;
        this.dob = dob;
        this.adminCode = adminCode;
        this.department = department;
        this.phone = phone;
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
}