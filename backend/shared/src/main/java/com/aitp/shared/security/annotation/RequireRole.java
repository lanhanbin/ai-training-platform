package com.aitp.shared.security.annotation;

import java.lang.annotation.*;

/**
 * 角色要求注解 — 标注在 Controller 方法上
 * 配合 RolePermissionInterceptor 使用
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequireRole {
    /** 允许的角色列表 */
    String[] value();

    /** 匹配模式：ANY=任一角色即可, ALL=必须拥有全部 */
    MatchMode mode() default MatchMode.ANY;

    enum MatchMode { ANY, ALL }
}
