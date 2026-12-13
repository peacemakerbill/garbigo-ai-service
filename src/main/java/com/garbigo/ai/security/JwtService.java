package com.garbigo.ai.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;

/**
 * Checks the signature and expiry of tokens issued by auth-service. The secret is Base64, exactly as auth-service
 * reads it. This service never issues tokens.
 */
@Component
public class JwtService {

    private final SecretKey key;

    public JwtService(@Value("${jwt.secret}") String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET is not set. Use the same value auth-service uses.");
        }
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret.trim()));
    }

    /** Throws JwtException when the token is forged, expired or malformed. */
    public Claims verify(String token) {
        try {
            return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        } catch (IllegalArgumentException e) {
            throw new JwtException("Malformed token");
        }
    }

    public String userId(Claims claims) {
        return claims.get("userId", String.class);
    }
}
