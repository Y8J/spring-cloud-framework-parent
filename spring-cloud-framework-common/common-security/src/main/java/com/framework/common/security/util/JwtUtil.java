package com.framework.common.security.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * JWT 工具类，提供 Token 生成、解析、校验功能。
 *
 * <p>作为 Spring Bean 注入，从 Nacos 配置中心读取 JWT 密钥（仅启动时加载，不加 @RefreshScope）。
 *
 * @author framework
 */
@Slf4j
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "security.jwt")
public class JwtUtil {

    /** JWT 密钥（仅启动时加载，不加 @RefreshScope） */
    private String secret;

    /** Access Token 过期时间（秒），默认 7200 */
    private long accessTokenExpire = 7200;

    /** Refresh Token 过期时间（秒），默认 604800（7天） */
    private long refreshTokenExpire = 604800;

    /**
     * 生成 SecretKey。
     */
    private SecretKey getSecretKey() {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    /**
     * 生成 Access Token。
     */
    public String generateAccessToken(Long userId, String username) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("username", username);
        claims.put("type", "access");
        return generateToken(String.valueOf(userId), claims, accessTokenExpire);
    }

    /**
     * 生成 Refresh Token。
     */
    public String generateRefreshToken(Long userId, String username) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("username", username);
        claims.put("type", "refresh");
        return generateToken(String.valueOf(userId), claims, refreshTokenExpire);
    }

    /**
     * 生成 JWT Token。
     */
    private String generateToken(String subject, Map<String, Object> claims, long expireSeconds) {
        SecretKey key = getSecretKey();
        Date now = new Date();
        Date expiration = new Date(now.getTime() + expireSeconds * 1000);

        return Jwts.builder()
                .subject(subject)
                .claims(claims)
                .issuedAt(now)
                .expiration(expiration)
                .signWith(key)
                .compact();
    }

    /**
     * 解析 JWT Token，获取 Claims。
     */
    public Claims parseToken(String token) {
        try {
            SecretKey key = getSecretKey();
            return Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (Exception e) {
            log.warn("JWT 解析失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 校验 Token 是否有效。
     */
    public boolean validateToken(String token) {
        Claims claims = parseToken(token);
        if (claims == null) {
            return false;
        }
        return !claims.getExpiration().before(new Date());
    }

    /**
     * 从 Token 中获取用户 ID。
     */
    public Long getUserIdFromToken(String token) {
        Claims claims = parseToken(token);
        if (claims == null) {
            return null;
        }
        return Long.valueOf(claims.getSubject());
    }

    /**
     * 从 Token 中获取用户名。
     */
    public String getUsernameFromToken(String token) {
        Claims claims = parseToken(token);
        if (claims == null) {
            return null;
        }
        Object username = claims.get("username");
        return username != null ? username.toString() : null;
    }

    /**
     * 获取 Access Token 过期时间（秒）。
     *
     * @return Access Token 过期时间，单位秒
     */
    public long getAccessTokenExpiration() {
        return accessTokenExpire;
    }

    /**
     * 获取 Token 剩余有效时间（毫秒），用于设置 Redis 黑名单 TTL。
     */
    public long getTokenRemainingTtl(String token) {
        Claims claims = parseToken(token);
        if (claims == null) {
            return 0;
        }
        long remaining = claims.getExpiration().getTime() - System.currentTimeMillis();
        return Math.max(remaining, 0);
    }
}
