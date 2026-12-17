package com.studentmarketplace.models;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class Student extends User {
    private String fullName;
    private String gender;
    private LocalDate dob;
    private String studentCode;
    private String faculty;
    private String major;
    private String phone;
    private String bio;

    public Student(Long userId, String username, String email, String passwordHash, String role, String status, LocalDateTime createdAt, LocalDateTime updatedAt,
                   String fullName, String gender, LocalDate dob, String studentCode, String faculty, String major, String phone, String bio) {
        super(userId, username, email, passwordHash, role, status, createdAt, updatedAt);
        this.fullName = fullName;
        this.gender = gender;
        this.dob = dob;
        this.studentCode = studentCode;
        this.faculty = faculty;
        this.major = major;
        this.phone = phone;
        this.bio = bio;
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

    public String getStudentCode() {
        return studentCode;
    }

    public void setStudentCode(String studentCode) {
        this.studentCode = studentCode;
    }

    public String getFaculty() {
        return faculty;
    }

    public void setFaculty(String faculty) {
        this.faculty = faculty;
    }

    public String getMajor() {
        return major;
    }

    public void setMajor(String major) {
        this.major = major;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }
}