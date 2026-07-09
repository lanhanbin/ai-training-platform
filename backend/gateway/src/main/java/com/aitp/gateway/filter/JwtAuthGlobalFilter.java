package com.aitp.gateway.filter;

import com.aitp.shared.security.JwtTokenProvider;
import io.jsonwebtoken.Claims;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

/**
 * JWT 全局鉴权过滤器
 * 职责：校验 Token → 注入用户上下文 Headers → 传递给下游微服务
 *
 * 公开路径直接放行，不校验 Token
 */
@Slf4j
@Component
public class JwtAuthGlobalFilter implements GlobalFilter, Ordered {

    private final JwtTokenProvider jwtTokenProvider;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    /** 不需要鉴权的公开路径 */
    private static final List<String> PUBLIC_PATHS = List.of(
            "/api/auth/login",
            "/api/auth/refresh",
            "/api/auth/register",
            "/actuator/**",
            "/"  // 前端静态资源
    );

    /** 公开路径前缀 (匹配所有子路径) */
    private static final List<String> PUBLIC_PREFIXES = List.of(
            "/assets/",
            "/favicon",
            "/ws/"  // WebSocket 在升级握手时由独立机制处理
    );

    public JwtAuthGlobalFilter(JwtTokenProvider jwtTokenProvider) {
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();

        // 1. 公开路径直接放行
        if (isPublicPath(path)) {
            return chain.filter(exchange);
        }

        // 2. 提取 Token
        String token = extractToken(exchange.getRequest());
        if (token == null || token.isEmpty()) {
            log.debug("未提供 Token, path={}", path);
            return unauthorized(exchange, "未登录，请先登录");
        }

        // 3. 校验 Token
        String validationError = validateAccessToken(token);
        if (validationError != null) {
            log.debug("Token 校验失败: {}, path={}", validationError, path);
            return unauthorized(exchange, validationError);
        }

        // 4. 注入用户上下文 Headers
        ServerHttpRequest mutatedRequest = injectUserHeaders(exchange.getRequest(), token);
        ServerWebExchange mutatedExchange = exchange.mutate().request(mutatedRequest).build();

        log.debug("Token 校验通过: userId={}, path={}",
                jwtTokenProvider.getUserId(token), path);
        return chain.filter(mutatedExchange);
    }

    @Override
    public int getOrder() {
        // 在 NettyRoutingFilter 之前执行，确保路由前完成鉴权
        return -100;
    }

    // ==================== 内部方法 ====================

    private boolean isPublicPath(String path) {
        // 精确/模式匹配
        for (String pattern : PUBLIC_PATHS) {
            if (pathMatcher.match(pattern, path)) {
                return true;
            }
        }
        // 前缀匹配
        for (String prefix : PUBLIC_PREFIXES) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private String extractToken(ServerHttpRequest request) {
        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        return null;
    }

    /**
     * 校验 AccessToken，返回 null 表示有效，返回字符串表示错误信息
     */
    private String validateAccessToken(String token) {
        if (!jwtTokenProvider.validateToken(token)) {
            return "Token 无效或已过期";
        }
        if (!jwtTokenProvider.isAccessToken(token)) {
            return "Token 类型错误，请使用 accessToken";
        }
        return null; // 校验通过
    }

    private ServerHttpRequest injectUserHeaders(ServerHttpRequest request, String token) {
        Claims claims = jwtTokenProvider.parseClaims(token);
        String userId = claims.get(JwtTokenProvider.CLAIM_USER_ID, String.class);
        String username = claims.get(JwtTokenProvider.CLAIM_USERNAME, String.class);
        String role = claims.get(JwtTokenProvider.CLAIM_ROLE, String.class);
        String permissions = claims.get(JwtTokenProvider.CLAIM_PERMISSIONS, String.class);

        return request.mutate()
                .header("X-User-Id", userId != null ? userId : "")
                .header("X-User-Username", username != null ? username : "")
                .header("X-User-Role", role != null ? role : "")
                .header("X-User-Permissions", permissions != null ? permissions : "")
                .build();
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = String.format(
                "{\"code\":401,\"message\":\"%s\",\"timestamp\":%d}", message, System.currentTimeMillis());
        DataBuffer buffer = response.bufferFactory()
                .wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }
}
