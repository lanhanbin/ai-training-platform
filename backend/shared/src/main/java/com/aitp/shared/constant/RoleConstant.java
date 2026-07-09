package com.aitp.shared.constant;

/**
 * 角色常量定义 — 与数据库 roles 表 code 字段保持一致
 */
public final class RoleConstant {

    private RoleConstant() {}

    public static final String SUPER_ADMIN = "SUPER_ADMIN";
    public static final String ADMIN = "ADMIN";
    public static final String ACADEMIC_AFFAIRS = "ACADEMIC_AFFAIRS";
    public static final String TEACHER = "TEACHER";
    public static final String STUDENT = "STUDENT";

    /** 前端映射: 后端大写 → 前端小写 */
    public static String toFrontend(String backendRole) {
        return backendRole != null ? backendRole.toLowerCase() : null;
    }

    /** 前端映射: 前端小写 → 后端大写 */
    public static String toBackend(String frontendRole) {
        return frontendRole != null ? frontendRole.toUpperCase() : null;
    }
}
