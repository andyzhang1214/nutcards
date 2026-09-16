package com.nutcards.admin.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * JWT 工具：生成与校验。用户端与管理端共用，通过 claims 里的 role 区分。
 */
@Component
public class JwtUtil {

    @Value("${admin.jwt-secret}")
    private String secret;

    @Value("${admin.jwt-expiration:86400000}")
    private long expiration; // 毫秒

    private SecretKey key() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /** 生成 token；extra 里可放 role 等自定义字段 */
    public String generate(String subject, Map<String, Object> extra) {
        Map<String, Object> claims = extra == null ? new HashMap<>() : new HashMap<>(extra);
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject(subject)
                .claims(claims)
                .issuedAt(new Date(now))
                .expiration(new Date(now + expiration))
                .signWith(key())
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(key())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String getSubject(String token) {
        return parse(token).getSubject();
    }

    public String getClaim(String token, String name) {
        return parse(token).get(name, String.class);
    }

    public boolean isExpired(String token) {
        return parse(token).getExpiration().before(new Date());
    }
}
