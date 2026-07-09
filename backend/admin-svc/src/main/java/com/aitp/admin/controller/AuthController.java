package com.aitp.admin.controller;

import com.aitp.admin.service.AuthService;
import com.aitp.shared.dto.*;
import com.aitp.shared.security.AuthContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    // ==================== 登录 ====================

    @PostMapping("/login")
    public ApiResponse<TokenResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {
        String ip = getClientIp(httpRequest);
        TokenResponse tokens = authService.login(request, ip);
        return ApiResponse.ok(tokens);
    }

    // ==================== 刷新令牌 ====================

    @PostMapping("/refresh")
    public ApiResponse<TokenResponse> refresh(
            @Valid @RequestBody RefreshTokenRequest request,
            HttpServletRequest httpRequest) {
        String ip = getClientIp(httpRequest);
        TokenResponse tokens = authService.refresh(request, ip);
        return ApiResponse.ok(tokens);
    }

    // ==================== 登出 ====================

    @PostMapping("/logout")
    public ApiResponse<Void> logout() {
        String userId = AuthContext.getUserId();
        if (userId != null) {
            authService.logout(userId);
        }
        return ApiResponse.ok();
    }

    // ==================== 当前用户信息 ====================

    @GetMapping("/me")
    public ApiResponse<UserInfo> me() {
        String userId = AuthContext.getUserId();
        if (userId == null) {
            return ApiResponse.unauthorized("未登录");
        }
        UserInfo userInfo = authService.getCurrentUser(userId);
        return ApiResponse.ok(userInfo);
    }

    // ==================== 注册 ====================

    @PostMapping("/register")
    public ApiResponse<UserInfo> register(@Valid @RequestBody RegisterRequest request) {
        UserInfo userInfo = authService.register(request);
        return ApiResponse.ok(userInfo);
    }

    // ==================== 工具方法 ====================

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        return ip;
    }
}
