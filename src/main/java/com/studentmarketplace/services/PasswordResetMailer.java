package com.studentmarketplace.services;

import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

public class PasswordResetMailer {
    private final RestClient client;
    private final String service, template, publicKey, privateKey;

    public PasswordResetMailer(RestClient client, String service, String template, String publicKey, String privateKey) {
        this.client = client;
        this.service = service;
        this.template = template;
        this.publicKey = publicKey;
        this.privateKey = privateKey;
    }

    void requireConfigured() {
        if (service.isBlank() || template.isBlank() || publicKey.isBlank() || privateKey.isBlank()) {
            throw new DeliveryException("Máy chủ chưa được cấu hình gửi email xác nhận.");
        }
    }

    public void send(String email, String code, String purpose) {
        requireConfigured();
        var message = Map.of("service_id", service, "template_id", template, "user_id", publicKey,
                "accessToken", privateKey, "template_params", Map.of("to_email", email, "code", code,
                        "purpose", purpose, "minutes", 10));
        try {
            client.post().uri("/api/v1.0/email/send")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(message)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException exception) {
            System.getLogger(PasswordResetMailer.class.getName()).log(System.Logger.Level.WARNING,
                    "Nhà cung cấp email trả mã HTTP {0}.", exception.getStatusCode().value());
            throw new DeliveryException("Chưa gửi được email xác nhận. Vui lòng thử lại.");
        } catch (RestClientException exception) {
            throw new DeliveryException("Không kết nối được dịch vụ gửi email. Vui lòng thử lại.");
        }
    }


    public static class DeliveryException extends RuntimeException {
        public DeliveryException(String message) {
            super(message);
        }
    }
}
