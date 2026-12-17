package com.studentmarketplace.services;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

public class RegistrationMailer {
    private final RestClient client;
    private final String apiKey;
    private final String sender;

    public RegistrationMailer(RestClient client, String apiKey, String sender) {
        this.client = client;
        this.apiKey = apiKey;
        this.sender = sender;
    }

    public void send(String email, String code) {
        if (apiKey.isBlank() || sender.isBlank()) {
            throw new DeliveryException("Máy chủ chưa được cấu hình gửi email xác nhận.");
        }
        var message = new EmailMessage(sender, List.of(email), "Mã xác nhận đăng ký VKU Student Marketplace",
                "Mã xác nhận của bạn là " + code + ". Mã có hiệu lực trong 10 phút.");
        try {
            client.post().uri("/emails")
                    .headers(headers -> headers.setBearerAuth(apiKey))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(message)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException exception) {
            System.getLogger(RegistrationMailer.class.getName()).log(System.Logger.Level.WARNING,
                    "Nhà cung cấp email trả mã HTTP {0}.", exception.getStatusCode().value());
            throw new DeliveryException("Chưa gửi được email xác nhận. Vui lòng thử lại.");
        } catch (RestClientException exception) {
            throw new DeliveryException("Không kết nối được dịch vụ gửi email. Vui lòng thử lại.");
        }
    }

    private record EmailMessage(String from, List<String> to, String subject, String text) {}

    public static class DeliveryException extends RuntimeException {
        public DeliveryException(String message) {
            super(message);
        }
    }
}
