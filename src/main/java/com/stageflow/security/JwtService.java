package com.stageflow.security;

import com.stageflow.entity.Utilisateur;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    private final SecretKey signingKey;
    private final long expirationMs;

    public JwtService(@Value("${stageflow.jwt.secret}") String secret,
                      @Value("${stageflow.jwt.expiration-ms}") long expirationMs) {
        byte[] keyBytes;
        try {
            keyBytes = Decoders.BASE64.decode(secret);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException(
                    "STAGEFLOW_JWT_SECRET must contain a valid Base64-encoded secret.", exception);
        }
        if (keyBytes.length < 32) {
            throw new IllegalArgumentException(
                    "STAGEFLOW_JWT_SECRET must decode to at least 32 bytes (256 bits).");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.expirationMs = expirationMs;
    }

    public String generateToken(Utilisateur utilisateur) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(utilisateur.getEmail())
                .claim("id", utilisateur.getId())
                .claim("ver", utilisateur.getVersionJeton())
                .claim("role", utilisateur.getRole().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(expirationMs)))
                .signWith(signingKey)
                .compact();
    }

    public Claims verifierSignature(String token) {
        return Jwts.parser().verifyWith(signingKey).build()
                .parseSignedClaims(token).getPayload();
    }

    public boolean estValide(Claims claims, Utilisateur compte) {
        Long version = claims.get("ver", Long.class);
        return compte.isActif() && compte.getId().equals(claims.get("id", Long.class))
                && compte.getEmail().equals(claims.getSubject())
                && compte.getRole().name().equals(claims.get("role", String.class))
                && compte.getVersionJeton() == (version == null ? 0L : version)
                && claims.getExpiration() != null && claims.getExpiration().after(new Date());
    }
}
