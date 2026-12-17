package com.studentmarketplace;

import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import com.studentmarketplace.services.AdminService;
import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.services.RegistrationMailer;
import com.studentmarketplace.services.RegistrationVerification;
import com.studentmarketplace.services.StudentService;

@SpringBootApplication
public class MarketplaceApplication {
    public static void main(String[] args) {
        SpringApplication.run(MarketplaceApplication.class, args);
    }

    @Bean
    AuthService authService(RegistrationVerification registrationVerification,
                            @Value("${REGISTRATION_EMAIL_VERIFICATION_ENABLED:false}") boolean verificationEnabled) {
        return new AuthService(registrationVerification, verificationEnabled);
    }

    @Bean
    RegistrationVerification registrationVerification(RegistrationMailer mailer) {
        return new RegistrationVerification(mailer, Clock.systemUTC());
    }

    @Bean
    RegistrationMailer registrationMailer(@Value("${RESEND_API_KEY:}") String apiKey,
                                          @Value("${REGISTRATION_EMAIL_FROM:}") String sender) {
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        var factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(10));
        return new RegistrationMailer(RestClient.builder()
                .baseUrl("https://api.resend.com")
                .requestFactory(factory)
                .build(), apiKey, sender);
    }

    @Bean
    StudentService studentService() {
        return new StudentService();
    }

    @Bean
    AdminService adminService() {
        return new AdminService();
    }
}
