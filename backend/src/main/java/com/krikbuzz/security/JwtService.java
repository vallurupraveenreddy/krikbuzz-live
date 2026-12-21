package com.krikbuzz.security;

import com.krikbuzz.entity.Role;
import com.krikbuzz.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {
    private final SecretKey key;
    private final long ttlMillis;

    public JwtService(@Value("${app.jwt-secret}") String secret, @Value("${app.jwt-ttl-minutes}") long ttlMinutes) {
        if (secret == null || secret.isBlank()
                || secret.getBytes(StandardCharsets.UTF_8).length < 32
                || secret.startsWith("change-me")
                || secret.startsWith("replace-with")) {
            throw new IllegalArgumentException(
                    "JWT_SECRET must be a strong secret of at least 32 bytes");
        }

        if (ttlMinutes < 1 || ttlMinutes > 1440) {
            throw new IllegalArgumentException(
                    "JWT lifetime must be between 1 and 1440 minutes");
        }

        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.ttlMillis = ttlMinutes * 60_000L;
    }

    public String create(User u) {
        Date now = new Date();
        return Jwts.builder().id(UUID.randomUUID().toString()).subject(String.valueOf(u.getId()))
                .claim("name", u.getName()).claim("email", u.getEmail()).claim("role", u.getRole().name())
                .issuedAt(now).expiration(new Date(now.getTime() + ttlMillis)).signWith(key).compact();
    }

    /** Throws if the signature is wrong or the token expired. */
    public AuthUser parse(String token) {
        Claims c = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        return new AuthUser(Long.valueOf(c.getSubject()), c.get("name", String.class), c.get("email", String.class),
                Role.valueOf(c.get("role", String.class)), c.getId());
    }

    public long remainingSeconds(String token) {
        Date exp = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload().getExpiration();
        return Math.max(1, (exp.getTime() - System.currentTimeMillis() + 999) / 1000);
    }
}
