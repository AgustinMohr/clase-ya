package com.claseya.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * Creates and parses HS256-signed JWTs.
 *
 * <p>The signing secret and token lifetime come from external configuration
 * ({@code jwt.secret} / {@code jwt.expiration}), never from code.
 *
 * <p>The token is intentionally free of personal data: only the user id ({@code sub}) and a
 * unique {@code jti} travel inside. Role and display data are resolved from the database on
 * every request ({@code /api/auth/me} for the UI). The token lives in an HttpOnly cookie and is
 * never exposed to JavaScript (SEC-002 / ADR-020).
 *
 * <p>The human-check token is signed with its own key, derived from the same secret (CR-05), so a
 * token of one kind can never validate as the other even if the claim checks change.
 */
@Service
public class JwtService {

    private static final String HUMAN_CHECK_KEY_LABEL = "claseya-human-check";

    private final SecretKey key;
    private final SecretKey humanCheckKey;
    private final long expirationSeconds;

    public JwtService(@Value("${jwt.secret}") String secret,
                      @Value("${jwt.expiration}") long expirationSeconds) {
        byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        this.key = Keys.hmacShaKeyFor(secretBytes);
        this.humanCheckKey = Keys.hmacShaKeyFor(deriveKey(secretBytes, HUMAN_CHECK_KEY_LABEL));
        this.expirationSeconds = expirationSeconds;
    }

    public String generateToken(AppUserDetails user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(user.getId().toString())
                .claim("ver", user.getSessionVersion())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(expirationSeconds)))
                .signWith(key)
                .compact();
    }

    public String generateHumanCheckToken(Duration ttl) {
        Instant now = Instant.now();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject("human-check")
                .claim("scope", "human")
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(humanCheckKey)
                .compact();
    }

    public boolean isHumanCheckToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(humanCheckKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return "human-check".equals(claims.getSubject())
                    && "human".equals(claims.get("scope"));
        } catch (JwtException | IllegalArgumentException ex) {
            return false;
        }
    }

    /**
     * Parses and validates the token (signature + expiration). Throws
     * {@link io.jsonwebtoken.JwtException} (or {@link IllegalArgumentException})
     * when the token is invalid or expired.
     */
    public Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String extractUserId(String token) {
        return parseToken(token).getSubject();
    }

    public long getExpirationSeconds() {
        return expirationSeconds;
    }

    /** HMAC-SHA256(secret, label): a separate 256-bit key per token kind from one secret. */
    private static byte[] deriveKey(byte[] secret, String label) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal(label.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HmacSHA256 is not available", ex);
        }
    }
}
