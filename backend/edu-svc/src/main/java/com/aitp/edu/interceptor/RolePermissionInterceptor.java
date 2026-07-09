package com.aitp.edu.interceptor;

import com.aitp.shared.security.AuthContext;
import com.aitp.shared.security.annotation.RequirePermission;
import com.aitp.shared.security.annotation.RequireRole;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;
import java.util.List;

@Slf4j
@Component
public class RolePermissionInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod hm)) {
            return true;
        }

        // 检查 @RequireRole
        RequireRole requireRole = hm.getMethodAnnotation(RequireRole.class);
        if (requireRole == null) {
            requireRole = hm.getBeanType().getAnnotation(RequireRole.class);
        }
        if (requireRole != null) {
            List<String> requiredRoles = Arrays.asList(requireRole.value());
            boolean hasRole = switch (requireRole.mode()) {
                case ALL -> requiredRoles.stream().allMatch(AuthContext::hasRole);
                case ANY -> requiredRoles.stream().anyMatch(AuthContext::hasRole);
            };
            if (!hasRole) {
                log.warn("角色不足: 需要 {}，当前 {}", requiredRoles, AuthContext.getRole());
                response.setStatus(403);
                return false;
            }
        }

        // 检查 @RequirePermission
        RequirePermission requirePerm = hm.getMethodAnnotation(RequirePermission.class);
        if (requirePerm == null) {
            requirePerm = hm.getBeanType().getAnnotation(RequirePermission.class);
        }
        if (requirePerm != null) {
            List<String> requiredPerms = Arrays.asList(requirePerm.value());
            boolean hasPerm = switch (requirePerm.mode()) {
                case ALL -> requiredPerms.stream().allMatch(AuthContext::hasPermission);
                case ANY -> requiredPerms.stream().anyMatch(AuthContext::hasPermission);
            };
            if (!hasPerm) {
                log.warn("权限不足: 需要 {}，当前 {}", requiredPerms, AuthContext.getPermissions());
                response.setStatus(403);
                return false;
            }
        }

        return true;
    }
}
