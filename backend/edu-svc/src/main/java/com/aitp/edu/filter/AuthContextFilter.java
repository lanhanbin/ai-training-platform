package com.aitp.edu.filter;

import com.aitp.shared.security.AuthContext;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 从 Gateway 注入的 Headers 中恢复用户认证上下文。
 * Gateway 的 JwtAuthGlobalFilter 已验证 JWT 并将用户信息写入 Headers。
 */
@Slf4j
@Component
@Order(1)
public class AuthContextFilter implements Filter {

    private static final String HEADER_USER_ID = "X-User-Id";
    private static final String HEADER_USERNAME = "X-User-Username";
    private static final String HEADER_ROLE = "X-User-Role";
    private static final String HEADER_PERMISSIONS = "X-User-Permissions";

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpReq = (HttpServletRequest) request;

        String userId = httpReq.getHeader(HEADER_USER_ID);
        String username = httpReq.getHeader(HEADER_USERNAME);
        String role = httpReq.getHeader(HEADER_ROLE);
        String permissionsHeader = httpReq.getHeader(HEADER_PERMISSIONS);

        if (StringUtils.hasText(userId)) {
            List<String> permissions = StringUtils.hasText(permissionsHeader)
                ? Arrays.asList(permissionsHeader.split(","))
                : Collections.emptyList();

            AuthContext.set(userId, username, role, permissions);
            log.debug("AuthContext 已恢复: userId={}, role={}", userId, role);
        }

        try {
            chain.doFilter(request, response);
        } finally {
            AuthContext.clear();
        }
    }
}
