package com.studentmarketplace;

import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import com.studentmarketplace.repositories.DatabaseConnection;
import com.studentmarketplace.services.AdminService;
import com.studentmarketplace.services.AuthMode;
import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.services.LoginAttemptService;
import com.studentmarketplace.services.RegistrationMailer;
import com.studentmarketplace.services.RegistrationVerification;
import com.studentmarketplace.services.StudentService;

@EnableScheduling
@SpringBootApplication(excludeName = "org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration")
public class MarketplaceApplication {
    public static void main(String[] args) {
        SpringApplication.run(MarketplaceApplication.class, args);
    }

    @Bean
    static BeanFactoryPostProcessor validateProduction(Environment environment) {
        return factory -> {
            if (environment.matchesProfiles("prod")) {
                DatabaseConnection.validateProduction();
                for (String name : List.of(
                        "RESEND_API_KEY", "REGISTRATION_EMAIL_FROM", "MARKETPLACE_PAYMENT_KEY")) {
                    if (System.getenv(name) == null || System.getenv(name).isBlank()) {
                        throw new IllegalStateException(name);
                    }
                }
            }
        };
    }

    @Bean
    AuthMode authMode(@Value("${marketplace.auth-mode}") AuthMode mode) {
        return mode;
    }

    @Bean
    AuthService authService(Environment environment, LoginAttemptService attempts, AuthMode mode,
                            RegistrationVerification registrationVerification,
                            @Value("${marketplace.verify-email:true}") boolean verificationEnabled) {
        return new AuthService(registrationVerification, environment.matchesProfiles("prod") || verificationEnabled, attempts, mode);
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
