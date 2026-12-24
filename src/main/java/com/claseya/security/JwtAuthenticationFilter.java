package com.claseya.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Stateless JWT authentication filter.
 *
 * <p>Browsers authenticate with the HttpOnly {@code CLASEYA_SESSION} cookie (SEC-002); the
 * integration suite/tooling may still use {@code Authorization: Bearer <token>}. On a valid
 * token it validates the signature, loads the account, and sets the {@code SecurityContext}.
 * When a Bearer header is present it is the only credential considered and the cookie is ignored:
 * those requests skip CSRF, so the cookie must not authenticate them (CR-04).
 * Invalid, expired, or tampered tokens leave the request unauthenticated. Disabled accounts are
 * never authenticated.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final AppUserDetailsService userDetailsService;

    public JwtAuthenticationFilter(JwtService jwtService, AppUserDetailsService userDetailsService) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = resolveToken(request);

        if (token != null) {
            try {
                Claims claims = jwtService.parseToken(token);
                String userId = claims.getSubject();
                AppUserDetails user = userDetailsService.loadUserById(UUID.fromString(userId));
                Object versionClaim = claims.get("ver");
                int tokenVersion = versionClaim instanceof Number number ? number.intValue() : -1;

                if (user.isEnabled()
                        && tokenVersion == user.getSessionVersion()
                        && SecurityContextHolder.getContext().getAuthentication() == null) {
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (JwtException | IllegalArgumentException | AuthenticationException e) {
                // Invalid token, or a valid token whose account no longer exists (BUG-02):
                // leave the request unauthenticated and let Spring Security answer 401.
            }
        }

        filterChain.doFilter(request, response);
    }

    private String resolveToken(HttpServletRequest request) {
        if (BearerToken.isPresent(request)) {
            return BearerToken.value(request);
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (AuthCookieFactory.SESSION_COOKIE.equals(cookie.getName())) {
                    return cookie.getValue();
                }
            }
        }
        return null;
    }
}
