package com.aitp.shared.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TokenResponse {

    private String accessToken;
    private String refreshToken;

    /** AccessToken 过期时间 (Unix 毫秒时间戳) */
    private long accessTokenExpiresAt;

    /** RefreshToken 过期时间 (Unix 毫秒时间戳) */
    private long refreshTokenExpiresAt;

    private String tokenType;

    @Builder.Default
    private UserInfo user = null;

    public static TokenResponse of(
            String accessToken, String refreshToken,
            long accessExpireMs, long refreshExpireMs,
            UserInfo user) {
        long now = System.currentTimeMillis();
        return TokenResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .accessTokenExpiresAt(now + accessExpireMs)
                .refreshTokenExpiresAt(now + refreshExpireMs)
                .tokenType("Bearer")
                .user(user)
                .build();
    }
}
