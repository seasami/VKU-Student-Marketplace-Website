package com.studentmarketplace.utilities;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

public class DateUtil {
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);

    private DateUtil() {
    }

    public static LocalDate today() {
        return LocalDate.now();
    }

    public static LocalDateTime now() {
        return LocalDateTime.now();
    }
    
    public static LocalDate formatDate(String date) {
        return LocalDate.parse(date, DATE_FORMATTER);
    }

    public static LocalDate parseRequiredDate(String date, String fieldName) {
        ValidationUtil.requireDate(date, fieldName);
        try {
            return formatDate(date);
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException(fieldName + " không tồn tại trên lịch.", exception);
        }
    }

    public static LocalDateTime formatDateTime(String dateTime) {
        return LocalDateTime.parse(dateTime, DATE_TIME_FORMATTER);
    }
}
