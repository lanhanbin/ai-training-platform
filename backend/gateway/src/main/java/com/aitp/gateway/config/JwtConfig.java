package com.aitp.gateway.config;

import com.aitp.shared.security.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class JwtConfig {

    @Value("${auth.jwt.secret:aitp-jwt-secret-key-2024-please-change-in-production}")
    private String jwtSecret;

    @Value("${auth.jwt.access-expire-minutes:30}")
    private int accessExpireMinutes;

    @Value("${auth.jwt.refresh-expire-days:7}")
    private int refreshExpireDays;

    @Bean
    public JwtTokenProvider jwtTokenProvider() {
        return new JwtTokenProvider(
                jwtSecret,
                accessExpireMinutes * 60L * 1000L,
                refreshExpireDays * 24L * 60L * 60L * 1000L
        );
    }
}
