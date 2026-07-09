package com.aitp.lab.interceptor;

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
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                             Object handler) throws Exception {
        if (!(handler instanceof HandlerMethod)) return true;

        HandlerMethod method = (HandlerMethod) handler;

        // Check @RequireRole
        RequireRole requireRole = method.getMethodAnnotation(RequireRole.class);
        if (requireRole != null) {
            List<String> required = Arrays.asList(requireRole.value());
            String userRole = AuthContext.getRole();
            boolean matched;
            if ("ALL".equals(requireRole.mode())) {
                matched = required.contains(userRole);
            } else {
                matched = required.stream().anyMatch(r -> r.equals(userRole));
            }
            if (!matched) {
                response.setStatus(403);
                response.getWriter().write("{\"code\":403,\"message\":\"权限不足\"}");
                return false;
            }
        }

        // Check @RequirePermission
        RequirePermission requirePerm = method.getMethodAnnotation(RequirePermission.class);
        if (requirePerm != null) {
            List<String> required = Arrays.asList(requirePerm.value());
            List<String> userPerms = AuthContext.getPermissions();
            boolean matched;
            if ("ALL".equals(requirePerm.mode())) {
                matched = userPerms.containsAll(required);
            } else {
                matched = required.stream().anyMatch(userPerms::contains);
            }
            if (!matched) {
                response.setStatus(403);
                response.getWriter().write("{\"code\":403,\"message\":\"权限不足\"}");
                return false;
            }
        }

        return true;
    }
}
