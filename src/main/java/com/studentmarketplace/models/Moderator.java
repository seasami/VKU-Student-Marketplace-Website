package com.studentmarketplace.models;

import java.time.LocalDate;

public record Moderator(Long userId, String fullName, String gender, LocalDate dob,
                        String moderatorCode, String department, String phone) {}
