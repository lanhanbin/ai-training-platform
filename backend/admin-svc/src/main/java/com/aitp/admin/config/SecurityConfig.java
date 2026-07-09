package com.aitp.admin.config;

import com.aitp.shared.security.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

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

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // 认证接口公开
                        .requestMatchers("/api/auth/login", "/api/auth/refresh", "/api/auth/register").permitAll()
                        // 内部健康检查
                        .requestMatchers("/actuator/**").permitAll()
                        // 其余需要认证（AuthContext 已有值才放行，由 Gateway 保障）
                        .anyRequest().authenticated()
                )
                .build();
    }
}
