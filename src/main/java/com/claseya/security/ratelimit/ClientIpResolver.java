package com.claseya.security.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

/**
 * Resolves the client IP. X-Forwarded-For is only trusted when explicitly enabled, because a
 * directly exposed app could otherwise be trivially spoofed.
 *
 * <p>The RFC 7239 {@code Forwarded} header is deliberately ignored (CR-01): the trusted proxy
 * (Vercel) overwrites X-Forwarded-For but passes a client-supplied {@code Forwarded} through, so
 * reading it would let anyone pick a fresh rate-limit bucket per request.
 */
@Component
public class ClientIpResolver {

    private final RateLimitProperties properties;

    public ClientIpResolver(RateLimitProperties properties) {
        this.properties = properties;
    }

    public String resolve(HttpServletRequest request) {
        if (properties.isTrustForwardedHeaders()) {
            String xForwardedFor = firstValid(firstSegment(request.getHeader("X-Forwarded-For")));
            if (xForwardedFor != null) {
                return xForwardedFor;
            }
        }
        return request.getRemoteAddr();
    }

    private String firstSegment(String header) {
        if (header == null || header.isBlank()) {
            return null;
        }
        int comma = header.indexOf(',');
        return comma < 0 ? header : header.substring(0, comma);
    }

    private String firstValid(String raw) {
        if (raw == null) {
            return null;
        }
        String normalized = normalize(raw.trim());
        return normalized == null ? null : normalized;
    }

    private String normalize(String value) {
        String candidate = stripQuotes(value);
        if (candidate.startsWith("[")) {
            int closing = candidate.indexOf(']');
            if (closing > 0) {
                candidate = candidate.substring(1, closing);
            }
        } else if (candidate.matches("^(\\d{1,3}\\.){3}\\d{1,3}:\\d+$")) {
            candidate = candidate.substring(0, candidate.lastIndexOf(':'));
        }
        return isIpLiteral(candidate) ? candidate : null;
    }

    private boolean isIpLiteral(String value) {
        if (value == null || value.isBlank() || value.length() > 45) {
            return false;
        }
        if (value.indexOf(':') >= 0) {
            return value.matches("[0-9a-fA-F:.%]+");
        }
        if (!value.matches("^(\\d{1,3}\\.){3}\\d{1,3}$")) {
            return false;
        }
        for (String octet : value.split("\\.")) {
            if (Integer.parseInt(octet) > 255) {
                return false;
            }
        }
        return true;
    }

    private String stripQuotes(String value) {
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }
}
