package com.aitp.lab.filter;

import com.aitp.shared.security.AuthContext;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Component
@Order(1)
public class AuthContextFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpReq = (HttpServletRequest) request;

        Map<String, String> headers = Map.of(
                "X-User-Id", nullToEmpty(httpReq.getHeader("X-User-Id")),
                "X-User-Username", nullToEmpty(httpReq.getHeader("X-User-Username")),
                "X-User-Role", nullToEmpty(httpReq.getHeader("X-User-Role")),
                "X-User-Permissions", nullToEmpty(httpReq.getHeader("X-User-Permissions"))
        );

        AuthContext.set(AuthContext.fromHeaders(headers));
        try {
            chain.doFilter(request, response);
        } finally {
            AuthContext.clear();
        }
    }

    private String nullToEmpty(String s) { return s == null ? "" : s; }
}
