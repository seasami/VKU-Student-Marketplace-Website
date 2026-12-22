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
import com.studentmarketplace.services.AdminProfileService;
import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.services.LoginAttemptService;
import com.studentmarketplace.services.PasswordResetMailer;
import com.studentmarketplace.services.PasswordResetVerification;
import com.studentmarketplace.services.StudentProfileService;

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
                        "EMAILJS_SERVICE_ID", "EMAILJS_TEMPLATE_ID", "EMAILJS_PUBLIC_KEY", "EMAILJS_PRIVATE_KEY", "MARKETPLACE_PAYMENT_KEY")) {
                    if (System.getenv(name) == null || System.getenv(name).isBlank()) {
                        throw new IllegalStateException(name);
                    }
                }
            }
        };
    }

    @Bean
    AuthService authService(LoginAttemptService attempts, PasswordResetVerification verification) {
        return new AuthService(verification, attempts);
    }

    @Bean
    PasswordResetVerification passwordResetVerification(PasswordResetMailer mailer) {
        return new PasswordResetVerification(mailer, Clock.systemUTC(), Thread::startVirtualThread);
    }

    @Bean
    PasswordResetMailer passwordResetMailer(@Value("${EMAILJS_SERVICE_ID:}") String service,
            @Value("${EMAILJS_TEMPLATE_ID:}") String template,
            @Value("${EMAILJS_PUBLIC_KEY:}") String publicKey,
            @Value("${EMAILJS_PRIVATE_KEY:}") String privateKey) {
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        var factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(10));
        return new PasswordResetMailer(RestClient.builder()
                .baseUrl("https://api.emailjs.com")
                .requestFactory(factory)
                .build(), service, template, publicKey, privateKey);
    }

    @Bean
    StudentProfileService studentProfileService() {
        return new StudentProfileService();
    }

    @Bean
    AdminProfileService adminProfileService() {
        return new AdminProfileService();
    }
}
