package com.aitp.shared.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * JWT 令牌工具 — 签发、校验、解析
 * 线程安全，可注入为 Spring Bean 或作为静态工具使用
 */
public class JwtTokenProvider {

    private final SecretKey secretKey;
    private final long accessExpirationMs;
    private final long refreshExpirationMs;

    public static final String CLAIM_USER_ID = "userId";
    public static final String CLAIM_USERNAME = "username";
    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_PERMISSIONS = "permissions";
    public static final String CLAIM_TOKEN_TYPE = "tokenType";
    public static final String TOKEN_TYPE_ACCESS = "access";
    public static final String TOKEN_TYPE_REFRESH = "refresh";

    /**
     * @param secret               JWT 签名密钥 (至少 256 bits)
     * @param accessExpirationMs   AccessToken 过期时间 (毫秒)
     * @param refreshExpirationMs  RefreshToken 过期时间 (毫秒)
     */
    public JwtTokenProvider(String secret, long accessExpirationMs, long refreshExpirationMs) {
        // 确保密钥 >= 256 bits (32 bytes) 以满足 HS256 要求
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            keyBytes = Arrays.copyOf(keyBytes, 32);
        }
        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
        this.accessExpirationMs = accessExpirationMs;
        this.refreshExpirationMs = refreshExpirationMs;
    }

    // ==================== 生成令牌 ====================

    /**
     * 签发 AccessToken (短期，默认 30 分钟)
     */
    public String generateAccessToken(String userId, String username, String role, Set<String> permissions) {
        Date now = new Date();
        return Jwts.builder()
                .subject(userId)
                .claim(CLAIM_USER_ID, userId)
                .claim(CLAIM_USERNAME, username)
                .claim(CLAIM_ROLE, role)
                .claim(CLAIM_PERMISSIONS, permissions != null ? String.join(",", permissions) : "")
                .claim(CLAIM_TOKEN_TYPE, TOKEN_TYPE_ACCESS)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + accessExpirationMs))
                .signWith(secretKey)
                .compact();
    }

    /**
     * 签发 RefreshToken (长期，默认 7 天)
     */
    public String generateRefreshToken(String userId) {
        Date now = new Date();
        return Jwts.builder()
                .subject(userId)
                .claim(CLAIM_USER_ID, userId)
                .claim(CLAIM_TOKEN_TYPE, TOKEN_TYPE_REFRESH)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + refreshExpirationMs))
                .signWith(secretKey)
                .compact();
    }

    // ==================== 校验令牌 ====================

    /**
     * 校验令牌是否有效
     */
    public boolean validateToken(String token) {
        try {
            parseClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * 校验并返回令牌中的 Claims；无效则抛异常
     */
    public Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * 安全解析（不抛异常），返回 Optional
     */
    public Optional<Claims> parseClaimsSafe(String token) {
        try {
            return Optional.of(parseClaims(token));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    // ==================== 从令牌提取信息 ====================

    public String getUserId(String token) {
        return parseClaims(token).get(CLAIM_USER_ID, String.class);
    }

    public String getUsername(String token) {
        return parseClaims(token).get(CLAIM_USERNAME, String.class);
    }

    public String getRole(String token) {
        return parseClaims(token).get(CLAIM_ROLE, String.class);
    }

    public Set<String> getPermissions(String token) {
        String perms = parseClaims(token).get(CLAIM_PERMISSIONS, String.class);
        if (perms == null || perms.isEmpty()) return Set.of();
        return Set.of(perms.split(","));
    }

    public String getTokenType(String token) {
        return parseClaims(token).get(CLAIM_TOKEN_TYPE, String.class);
    }

    public boolean isAccessToken(String token) {
        return TOKEN_TYPE_ACCESS.equals(getTokenType(token));
    }

    public boolean isRefreshToken(String token) {
        return TOKEN_TYPE_REFRESH.equals(getTokenType(token));
    }

    // ==================== 过期信息 ====================

    public long getAccessExpirationMs() {
        return accessExpirationMs;
    }

    public long getRefreshExpirationMs() {
        return refreshExpirationMs;
    }
}
