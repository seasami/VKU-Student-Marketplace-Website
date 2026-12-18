package com.studentmarketplace.controllers;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.studentmarketplace.services.AuthService;
import com.studentmarketplace.services.AvatarService;

@Configuration(proxyBeanMethods = false)
public class StorefrontConfiguration implements WebMvcConfigurer {
    private final AuthService auth;
    private final AvatarService avatars;

    public StorefrontConfiguration(AuthService auth, AvatarService avatars) {
        this.auth = auth;
        this.avatars = avatars;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler,
                                   ModelAndView page) throws Exception {
                if (page == null || page.getViewName() == null || page.getViewName().startsWith("redirect:")) {
                    return;
                }
                response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
                var account = auth.getHeaderAccount(request);
                if (account.isPresent()) {
                    var signedIn = account.get();
                    page.addObject("siteAccount", signedIn);
                    page.addObject("siteHasAvatar", avatars.exists(signedIn.userId()));
                }
            }
        });
    }
}
