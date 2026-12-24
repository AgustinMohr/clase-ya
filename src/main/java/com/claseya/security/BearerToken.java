package com.claseya.security;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Single rule for the {@code Authorization: Bearer} credential (CR-04), shared by the CSRF matcher
 * and the authentication filter: a request that carries it is exempt from CSRF, so it is also
 * authenticated only with it. The scheme is case-insensitive (RFC 7235).
 */
final class BearerToken {

    private static final String PREFIX = "Bearer ";

    private BearerToken() {
    }

    static boolean isPresent(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        return header != null && header.regionMatches(true, 0, PREFIX, 0, PREFIX.length());
    }

    /** @return the token after the scheme, or {@code null} when there is no Bearer header. */
    static String value(HttpServletRequest request) {
        return isPresent(request)
                ? request.getHeader("Authorization").substring(PREFIX.length()).trim()
                : null;
    }
}
