package com.openpis.common.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Objects;

@Component
public class JwtUtil {

    private static final int MIN_SECRET_BYTES = 32;

    @Value("${jwt.secret:openpis_default_secret_key_need_at_least_32_bytes}")
    private String secret;

    @Value("${jwt.expiration:86400000}")
    private Long expiration;

    private volatile SecretKey cachedKey;
    private volatile String cachedSecret;

    @PostConstruct
    public void init() {
        getKey();
    }

    private SecretKey getKey() {
        String currentSecret = this.secret;
        if (cachedKey != null && Objects.equals(cachedSecret, currentSecret)) {
            return cachedKey;
        }
        synchronized (this) {
            if (cachedKey == null || !Objects.equals(cachedSecret, this.secret)) {
                byte[] keyBytes = this.secret == null
                        ? new byte[0]
                        : this.secret.getBytes(StandardCharsets.UTF_8);
                if (keyBytes.length < MIN_SECRET_BYTES) {
                    throw new IllegalStateException("JWT secret length must be at least 32 bytes");
                }
                this.cachedKey = Keys.hmacShaKeyFor(keyBytes);
                this.cachedSecret = this.secret;
            }
            return cachedKey;
        }
    }

    public String generateToken(String username, String role) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expiration);

        return Jwts.builder()
                .subject(username)
                .claim("role", role)
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(getKey())
                .compact();
    }

    public String getUsernameFromToken(String token) {
        return parseToken(token).getSubject();
    }

    public String getRoleFromToken(String token) {
        return parseToken(token).get("role", String.class);
    }

    public boolean validateToken(String token) {
        try {
            parseToken(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(getKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
