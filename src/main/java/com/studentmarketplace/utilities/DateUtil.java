package com.studentmarketplace.utilities;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

public class DateUtil {
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);

    private DateUtil() {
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
}
