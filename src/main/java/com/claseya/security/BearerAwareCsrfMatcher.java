package com.claseya.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * CSRF applies to cookie-authenticated unsafe methods. Requests carrying a Bearer token are not
 * vulnerable to CSRF (a cross-site page cannot set that header), so API clients keep working.
 * Such requests are authenticated only with the Bearer token, never with the cookie (CR-04).
 */
public class BearerAwareCsrfMatcher implements RequestMatcher {

    @Override
    public boolean matches(HttpServletRequest request) {
        if (BearerToken.isPresent(request)) {
            // CR-04: safe only because JwtAuthenticationFilter then ignores the session cookie.
            return false;
        }
        String method = request.getMethod();
        return !("GET".equals(method) || "HEAD".equals(method) || "TRACE".equals(method) || "OPTIONS".equals(method));
    }
}
