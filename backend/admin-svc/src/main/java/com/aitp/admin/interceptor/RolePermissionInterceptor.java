package com.aitp.admin.interceptor;

import com.aitp.shared.security.AuthContext;
import com.aitp.shared.security.annotation.RequirePermission;
import com.aitp.shared.security.annotation.RequireRole;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.lang.reflect.Method;
import java.util.List;

/**
 * RBAC 权限拦截器
 * 读取方法上的 @RequireRole / @RequirePermission 注解，与 AuthContext 中的角色/权限做比对
 */
@Slf4j
public class RolePermissionInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                             Object handler) throws Exception {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        Method method = handlerMethod.getMethod();
        Class<?> clazz = handlerMethod.getBeanType();

        // 先检查类级别注解，再检查方法级别 (方法级覆盖类级)
        RequireRole classRole = clazz.getAnnotation(RequireRole.class);
        RequireRole methodRole = method.getAnnotation(RequireRole.class);
        RequirePermission classPerm = clazz.getAnnotation(RequirePermission.class);
        RequirePermission methodPerm = method.getAnnotation(RequirePermission.class);

        // 如果方法和类都没有注解，放行
        if (methodRole == null && classRole == null
                && methodPerm == null && classPerm == null) {
            return true;
        }

        // 检查角色
        if (methodRole != null ? !checkRole(methodRole) : (classRole != null && !checkRole(classRole))) {
            response.setContentType("application/json;charset=UTF-8");
            response.setStatus(403);
            response.getWriter().write("{\"code\":403,\"message\":\"没有操作权限\"}");
            return false;
        }

        // 检查权限
        if (methodPerm != null ? !checkPermission(methodPerm) : (classPerm != null && !checkPermission(classPerm))) {
            response.setContentType("application/json;charset=UTF-8");
            response.setStatus(403);
            response.getWriter().write("{\"code\":403,\"message\":\"没有操作权限\"}");
            return false;
        }

        return true;
    }

    private boolean checkRole(RequireRole annotation) {
        String[] requiredRoles = annotation.value();
        List<String> userPermissions = AuthContext.getPermissions();

        // SUPER_ADMIN 拥有所有权限
        if (AuthContext.hasRole("SUPER_ADMIN")) {
            return true;
        }

        if (annotation.mode() == RequireRole.MatchMode.ANY) {
            return AuthContext.hasAnyRole(requiredRoles);
        } else {
            for (String role : requiredRoles) {
                if (!AuthContext.hasRole(role)) return false;
            }
            return true;
        }
    }

    private boolean checkPermission(RequirePermission annotation) {
        String[] requiredPerms = annotation.value();
        List<String> userPermissions = AuthContext.getPermissions();

        // SUPER_ADMIN 拥有所有权限
        if (AuthContext.hasRole("SUPER_ADMIN")) {
            return true;
        }

        if (annotation.mode() == RequirePermission.MatchMode.ANY) {
            for (String perm : requiredPerms) {
                if (userPermissions.contains(perm)) return true;
            }
            return false;
        } else {
            for (String perm : requiredPerms) {
                if (!userPermissions.contains(perm)) return false;
            }
            return true;
        }
    }
}
