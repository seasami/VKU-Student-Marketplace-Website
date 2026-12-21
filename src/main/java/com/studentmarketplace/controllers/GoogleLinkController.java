package com.studentmarketplace.controllers;

import java.io.IOException;
import java.sql.SQLException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;

import com.studentmarketplace.services.GoogleAccountService;

@Controller
@ConditionalOnExpression("!'${marketplace.auth-mode}'.equalsIgnoreCase('local')")
public class GoogleLinkController {
    private final GoogleAccountService google;
    private final DefaultOAuth2AuthorizationRequestResolver resolver;
    private final HttpSessionOAuth2AuthorizationRequestRepository requests =
            new HttpSessionOAuth2AuthorizationRequestRepository();

    public GoogleLinkController(GoogleAccountService google, ClientRegistrationRepository clients) {
        this.google = google;
        resolver = new DefaultOAuth2AuthorizationRequestResolver(clients, "/oauth2/authorization");
        resolver.setAuthorizationRequestCustomizer(builder ->
                builder.additionalParameters(params -> params.put("prompt", "select_account")));
    }

    @PostMapping("/account/google/switch")
    public void switchAccount(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var pending = google.pending(request);
        if (pending == null || pending.needsPassword()) {
            response.sendRedirect("/login");
            return;
        }
        var authorization = resolver.resolve(request, "google");
        requests.saveAuthorizationRequest(authorization, request, response);
        response.sendRedirect(authorization.getAuthorizationRequestUri());
    }

    @PostMapping({"/account/google/link", "/account/google/reset"})
    public void link(HttpServletRequest request, HttpServletResponse response) throws SQLException, IOException {
        var authorization = resolver.resolve(request, "google");
        if (request.getServletPath().endsWith("/reset")) google.startReset(request, authorization.getState());
        else google.startLink(request, authorization.getState());
        requests.saveAuthorizationRequest(authorization, request, response);
        response.sendRedirect(authorization.getAuthorizationRequestUri());
    }
}
