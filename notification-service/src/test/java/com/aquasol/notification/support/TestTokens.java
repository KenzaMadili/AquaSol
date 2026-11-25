package com.aquasol.notification.support;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.util.Date;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/** Fabrique de JWT pour les tests, au meme format que celui du User Service. */
public final class TestTokens {

    public static final String SECRET = "test-secret-test-secret-test-secret-123";

    private TestTokens() {
    }

    public static String token(long userId, String role) {
        return build(userId, role, SECRET, System.currentTimeMillis() + 3_600_000);
    }

    public static String expired(long userId, String role) {
        return build(userId, role, SECRET, System.currentTimeMillis() - 60_000);
    }

    public static String signedWithWrongSecret(long userId, String role) {
        return build(userId, role, "another-secret-another-secret-another-1", System.currentTimeMillis() + 3_600_000);
    }

    private static String build(long userId, String role, String secret, long expiresAtMillis) {
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("email", "user" + userId + "@aquasol.test")
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(new Date(expiresAtMillis))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(UTF_8)))
                .compact();
    }
}
