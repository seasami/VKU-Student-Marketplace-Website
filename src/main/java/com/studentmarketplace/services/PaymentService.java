package com.studentmarketplace.services;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.SecretKey;

public class PaymentService {
    private static final String PAYMENT_CODE_HASH_ALGORITHM = "HmacSHA256";

    public static String hashPaymentCode(String paymentCode, SecretKey key) {
        if (paymentCode == null || paymentCode.isBlank()) {
            throw new IllegalArgumentException("Mã thanh toán không được để trống.");
        }
        if (key == null) {
            throw new IllegalArgumentException("Thiếu khóa.");
        }

        try {
            Mac mac = Mac.getInstance(PAYMENT_CODE_HASH_ALGORITHM);
            mac.init(key);
            return HexFormat.of().formatHex(mac.doFinal(paymentCode.getBytes(StandardCharsets.UTF_8)));
        } catch (InvalidKeyException e) {
            throw new IllegalArgumentException("Khóa không hợp lệ.", e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Môi trường không hỗ trợ HmacSHA256.", e);
        }
    }
}
