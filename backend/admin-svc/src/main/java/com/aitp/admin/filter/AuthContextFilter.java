package com.aitp.admin.filter;

import com.aitp.shared.security.AuthContext;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

/**
 * 从 Gateway 传递的 HTTP Headers 中恢复 AuthContext
 * 在 Gateway 已验证 JWT 并设置了 X-User-* 头
 */
@Slf4j
public class AuthContextFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        try {
            String userId = httpRequest.getHeader("X-User-Id");
            if (userId != null && !userId.isEmpty()) {
                String username = httpRequest.getHeader("X-User-Username");
                String role = httpRequest.getHeader("X-User-Role");
                String perms = httpRequest.getHeader("X-User-Permissions");
                List<String> permList = (perms != null && !perms.isEmpty())
                        ? Arrays.asList(perms.split(","))
                        : List.of();

                AuthContext ctx = new AuthContext(userId, username, role, permList);
                AuthContext.set(ctx);
                log.debug("AuthContext set: userId={}, role={}", userId, role);
            }
            chain.doFilter(request, response);
        } finally {
            AuthContext.clear();
        }
    }
}
