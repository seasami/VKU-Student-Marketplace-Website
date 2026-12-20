package com.studentmarketplace.utilities;

import java.time.LocalDate;
import java.time.Period;

public class ValidationUtil {
    private ValidationUtil() {
    }

    public static void requireText(String text, String fieldName, int maxLength) {
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + " không được để trống.");
        }
        if (text.length() > maxLength) {
            throw new IllegalArgumentException(fieldName + " không được vượt quá " + maxLength + " ký tự.");
        }
    }

    public static void requireEmail(String email) {
        requireText(email, "Email", 254);
        if (!email.matches("[A-Za-z0-9+_-]+(?:\\.[A-Za-z0-9+_-]+)*@"
                + "(?:[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?\\.)+[A-Za-z]{2,63}")) {
            throw new IllegalArgumentException("Email phải có định dạng hợp lệ, ví dụ ten@vku.udn.vn.");
        }
    }

    public static String requireVkuEmail(String email) {
        String address = email == null ? null : email.strip();
        requireEmail(address);
        int separator = address.lastIndexOf('@');
        String domain = address.substring(separator + 1);
        if (!domain.equalsIgnoreCase("vku.udn.vn")) {
            throw new IllegalArgumentException("Đăng ký yêu cầu email có đuôi @vku.udn.vn.");
        }
        return address.substring(0, separator) + "@vku.udn.vn";
    }

    public static void requirePassword(String password) {
        if (password != null) PasswordUtil.requireBcryptLength(password);
        requireText(password, "Mật khẩu", 128);
        if (password.length() < 8) {
            throw new IllegalArgumentException("Mật khẩu phải có ít nhất 8 ký tự.");
        }
    }

    public static void requireNumber(String numberStr, String fieldName) {
        requireText(numberStr, fieldName, 100);
        try {
            Double.parseDouble(numberStr);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(fieldName + " phải là một số hợp lệ.");
        }
        if (Double.parseDouble(numberStr) < 0) {
            throw new IllegalArgumentException(fieldName + " phải là một số không âm.");
        }
    }

    public static void requireDate(String dateStr, String fieldName) {
        requireText(dateStr, fieldName, 10);
        if (!dateStr.matches("^\\d{2}/\\d{2}/\\d{4}$")) {
            throw new IllegalArgumentException(fieldName + " phải có định dạng dd/MM/yyyy.");
        }
    }

    public static void numRange(String numberStr, String fieldName, double min, double max) {
        requireNumber(numberStr, fieldName);
        double number = Double.parseDouble(numberStr);
        if (number < min || number > max) {
            throw new IllegalArgumentException(fieldName + " phải nằm trong khoảng từ " + min + " đến " + max + ".");
        }
    }

    public static void oneOf(String value, String field, String... allowedValues) {
        for (String allowedValue : allowedValues) {
            if (allowedValue.equals(value)) {
                return;
            }
        }
        throw new IllegalArgumentException(
                field + " chỉ nhận: " + String.join(", ", allowedValues));
    }

    public static Long parseId(String input) {
        requireText(input, "ID", 19);
        if (!input.matches("[0-9]+")) {
            throw new IllegalArgumentException("ID phải là số nguyên dương.");
        }
        try {
            Long id = Long.valueOf(input);
            if (id == 0L) {
                throw new IllegalArgumentException("ID phải là số nguyên dương.");
            }
            return id;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("ID vượt quá giới hạn của kiểu Long.", exception);
        }
    }

    public static void requireId(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("ID không hợp lệ.");
        }
    }

    public static void textRange(String text, String fieldName, int minLength, int maxLength) {
        requireText(text, fieldName, maxLength);
        if (text.length() < minLength) {
            throw new IllegalArgumentException(fieldName + " phải có ít nhất " + minLength + " ký tự.");
        }

        if (text.length() > maxLength) {
            throw new IllegalArgumentException(fieldName + " không được vượt quá " + maxLength + " ký tự.");
        }
    }

    public static String normalizeBio(String bio) {
        if (bio == null || bio.isBlank()) {
            return null;
        }
        ValidationUtil.requireText(bio, "Tiểu sử", 500);
        return bio;
    }

    public static void requirePhoneNumber(String phoneNumber) {
        requireText(phoneNumber, "Số điện thoại", 15);
        if (!phoneNumber.matches("^\\+?[0-9]{7,15}$")) {
            throw new IllegalArgumentException("Số điện thoại không hợp lệ.");
        }
    }

    public static void requireAge(LocalDate dob) {
        LocalDate today = LocalDate.now();
        Period age = Period.between(dob, today);
        if (age.getYears() < 18) {
            throw new IllegalArgumentException("Người dùng phải ít nhất 18 tuổi.");
        }
    }
}
