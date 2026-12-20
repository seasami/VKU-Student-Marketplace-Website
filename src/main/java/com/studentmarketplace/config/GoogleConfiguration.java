package com.studentmarketplace.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;

@Configuration
@ConditionalOnExpression("!'${marketplace.auth-mode}'.equalsIgnoreCase('local')")
public class GoogleConfiguration {
    @Bean
    ClientRegistrationRepository google(@Value("${GOOGLE_CLIENT_ID}") String id,
                                        @Value("${GOOGLE_CLIENT_SECRET}") String secret) {
        if (id.isBlank() || secret.isBlank()) throw new IllegalStateException("GOOGLE_CLIENT_ID / GOOGLE_CLIENT_SECRET");
        return new InMemoryClientRegistrationRepository(ClientRegistration.withRegistrationId("google")
                .clientName("Google").clientId(id).clientSecret(secret)
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("{baseUrl}/login/oauth2/code/google")
                .scope("openid", "email", "profile")
                .authorizationUri("https://accounts.google.com/o/oauth2/v2/auth")
                .tokenUri("https://oauth2.googleapis.com/token")
                .issuerUri("https://accounts.google.com")
                .jwkSetUri("https://www.googleapis.com/oauth2/v3/certs")
                .userNameAttributeName("sub").build());
    }
}
