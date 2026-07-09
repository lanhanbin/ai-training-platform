# 初始化数据库 — 创建表结构
-- 由 Docker Compose 自动执行（首次启动）

CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- 角色表
CREATE TABLE IF NOT EXISTS roles (
    id          VARCHAR(32) PRIMARY KEY,
    name        VARCHAR(50) NOT NULL,
    description VARCHAR(200),
    created_at  TIMESTAMP DEFAULT NOW()
);

-- 用户表
CREATE TABLE IF NOT EXISTS users (
    id            UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    username      VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(200) NOT NULL,
    real_name     VARCHAR(50),
    email         VARCHAR(100),
    phone         VARCHAR(20),
    role_id       VARCHAR(32) REFERENCES roles(id),
    class_name    VARCHAR(100),
    status        VARCHAR(20) DEFAULT 'active',
    created_at    TIMESTAMP DEFAULT NOW(),
    updated_at    TIMESTAMP DEFAULT NOW()
);

-- 权限表
CREATE TABLE IF NOT EXISTS permissions (
    id          VARCHAR(64) PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    resource    VARCHAR(100),
    action      VARCHAR(50)
);

-- 角色-权限关联
CREATE TABLE IF NOT EXISTS role_permissions (
    role_id       VARCHAR(32) REFERENCES roles(id),
    permission_id VARCHAR(64) REFERENCES permissions(id),
    PRIMARY KEY (role_id, permission_id)
);

-- ===== 种子数据 =====
INSERT INTO roles (id, name, description) VALUES
('student', '学生', '课程学习、实验操作、作业提交'),
('teacher', '教师', '课程管理、班级管理、作业批改、成绩分析'),
('admin', '管理员', '系统运维、用户管理、GPU管理、安全审计')
ON CONFLICT (id) DO NOTHING;

INSERT INTO permissions (id, name, resource, action) VALUES
('course:read', '查看课程', 'course', 'read'),
('course:write', '编辑课程', 'course', 'write'),
('course:delete', '删除课程', 'course', 'delete'),
('lab:use', '使用实验环境', 'lab', 'use'),
('lab:manage', '管理实验环境', 'lab', 'manage'),
('user:manage', '管理用户', 'user', 'manage'),
('gpu:monitor', 'GPU监控', 'gpu', 'monitor'),
('gpu:manage', 'GPU管理', 'gpu', 'manage'),
('model:manage', '模型管理', 'model', 'manage'),
('audit:read', '查看审计日志', 'audit', 'read'),
('system:config', '系统配置', 'system', 'config')
ON CONFLICT (id) DO NOTHING;
