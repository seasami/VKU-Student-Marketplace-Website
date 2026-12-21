package com.studentmarketplace.config;

import org.springframework.context.annotation.Bean;
import com.studentmarketplace.services.GoogleAccountService;
import com.studentmarketplace.services.AuthMode;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfiguration {
    @Bean
    SecurityFilterChain marketplace(HttpSecurity http, AuthMode mode, GoogleAccountService google) throws Exception {
        if (mode.googleEnabled()) {
            http.oauth2Login(login -> login.loginPage("/login")
                    .failureHandler((request, response, error) -> {
                        if (google.isLinkCallback(request)) {
                            response.sendRedirect(google.cancelLink(request));
                        } else {
                            response.sendRedirect("/login?googleError=1");
                        }
                    })
                    .successHandler((request, response, authentication) -> {
                        var token = ((OidcUser) authentication.getPrincipal()).getIdToken();
                        SecurityContextHolder.clearContext();
                        try {
                            response.sendRedirect(google.begin(request, token));
                        } catch (IllegalArgumentException | SecurityException e) {
                            response.sendRedirect("/login?googleError=1");
                        } catch (java.sql.SQLException e) {
                            throw new jakarta.servlet.ServletException("Không thể truy cập tài khoản.", e);
                        }
                    }));
        }
        return http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .exceptionHandling(errors -> errors.accessDeniedHandler((request, response, error) -> {
                    response.setStatus(403);
                    response.setContentType("application/json;charset=UTF-8");
                    response.getWriter().write("""
                            {"message":"Mã CSRF thiếu hoặc không hợp lệ. Vui lòng tải lại trang."}
                            """);
                })).build();
    }
}
