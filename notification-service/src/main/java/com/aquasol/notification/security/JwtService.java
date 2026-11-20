package com.aquasol.notification.security;

import static java.nio.charset.StandardCharsets.UTF_8;

import javax.crypto.SecretKey;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Verifie les JWT emis par le User Service (HMAC, secret partage JWT_SECRET).
 * L'algorithme (HS256/384/512) est lu dans l'en-tete du token : rien a fixer en dur.
 * Ce service ne GENERE jamais de token (code identique au Farm Service).
 */
@Component
public class JwtService {

    private final SecretKey key;

    public JwtService(@Value("${jwt.secret}") String secret) {
        if (secret == null || secret.getBytes(UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET manquant ou trop court (minimum 32 caracteres)");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(UTF_8));
    }

    /** @throws JwtException ou IllegalArgumentException si le token est invalide, expire ou incomplet */
    public AuthenticatedUser parse(String token) {
        Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();

        String role = claims.get("role", String.class);
        if (role == null || role.isBlank()) {
            throw new JwtException("Claim 'role' manquant");
        }
        Long userId = Long.parseLong(claims.getSubject()); // sub = "1", "2"...
        return new AuthenticatedUser(userId, claims.get("email", String.class), role);
    }
}
