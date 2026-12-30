package com.glowdesk.security;

import com.glowdesk.config.GlowDeskProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {

    public record TokenPayload(String token, String jti, Instant expiresAt) {
    }

    private final SecretKey key;
    private final GlowDeskProperties properties;

    public JwtService(GlowDeskProperties properties) {
        this.properties = properties;
        String secret = properties.getJwt().getSecret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET 未配置或长度不足 32 字节，请检查环境变量或 application-local.yml");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public TokenPayload createAccessToken(Long userId, Long tenantId, String userType) {
        String jti = UUID.randomUUID().toString().replace("-", "");
        Instant now = Instant.now();
        Instant expiresAt = now.plus(properties.getJwt().getAccessTokenMinutes(), ChronoUnit.MINUTES);
        String token = Jwts.builder()
                .issuer(properties.getJwt().getIssuer())
                .subject(String.valueOf(userId))
                .id(jti)
                .claim("tenantId", tenantId)
                .claim("userType", userType)
                .claim("type", "ACCESS")
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(key)
                .compact();
        return new TokenPayload(token, jti, expiresAt);
    }

    public Claims parse(String token) throws JwtException {
        return Jwts.parser()
                .verifyWith(key)
                .requireIssuer(properties.getJwt().getIssuer())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public long accessTokenSeconds() {
        return properties.getJwt().getAccessTokenMinutes() * 60;
    }

    public long refreshTokenDays() {
        return properties.getJwt().getRefreshTokenDays();
    }
}
