package com.aitp.shared.security;

import java.util.List;
import java.util.Map;

/**
 * 认证上下文 — 从 Gateway 传递的用户信息
 * 下游服务通过此对象获取当前请求的用户身份
 */
public class AuthContext {

    private final String userId;
    private final String username;
    private final String role;
    private final List<String> permissions;

    private static final ThreadLocal<AuthContext> HOLDER = new ThreadLocal<>();

    public AuthContext(String userId, String username, String role, List<String> permissions) {
        this.userId = userId;
        this.username = username;
        this.role = role;
        this.permissions = permissions != null ? permissions : List.of();
    }

    // ==================== ThreadLocal 存取 ====================

    public static void set(AuthContext ctx) {
        HOLDER.set(ctx);
    }

    public static AuthContext get() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }

    // ==================== 便捷方法 ====================

    public static String getUserId() {
        AuthContext ctx = get();
        return ctx != null ? ctx.userId : null;
    }

    public static String getUsername() {
        AuthContext ctx = get();
        return ctx != null ? ctx.username : null;
    }

    public static String getRole() {
        AuthContext ctx = get();
        return ctx != null ? ctx.role : null;
    }

    public static List<String> getPermissions() {
        AuthContext ctx = get();
        return ctx != null ? ctx.permissions : List.of();
    }

    public static boolean hasRole(String role) {
        AuthContext ctx = get();
        return ctx != null && ctx.role != null && ctx.role.equalsIgnoreCase(role);
    }

    public static boolean hasPermission(String permission) {
        AuthContext ctx = get();
        return ctx != null && ctx.permissions.contains(permission);
    }

    public static boolean hasAnyRole(String... roles) {
        AuthContext ctx = get();
        if (ctx == null || ctx.role == null) return false;
        for (String role : roles) {
            if (ctx.role.equalsIgnoreCase(role)) return true;
        }
        return false;
    }

    // ==================== 从 HTTP Headers 构建 ====================

    public static AuthContext fromHeaders(Map<String, String> headers) {
        String userId = headers.get("X-User-Id");
        String username = headers.get("X-User-Username");
        String role = headers.get("X-User-Role");
        String perms = headers.get("X-User-Permissions");
        List<String> permList = (perms != null && !perms.isEmpty())
                ? List.of(perms.split(","))
                : List.of();
        return new AuthContext(userId, username, role, permList);
    }

    // ==================== Getters ====================

    public String getUserId() { return userId; }
    public String getUsername() { return username; }
    public String getRole() { return role; }
    public List<String> getPermissions() { return permissions; }

    public Map<String, String> toHeaders() {
        return Map.of(
                "X-User-Id", userId != null ? userId : "",
                "X-User-Username", username != null ? username : "",
                "X-User-Role", role != null ? role : "",
                "X-User-Permissions", String.join(",", permissions)
        );
    }
}
