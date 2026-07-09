-- ============================================================
-- AI通识实训平台 — 共享基础表（用户/角色/学期/院系）
-- 说明：这些表被多个微服务共享，统一放在 edu-svc 中管理
-- Flyway: V1__shared_schema.sql
-- ============================================================

-- 机构/学校信息
CREATE TABLE IF NOT EXISTS institutions (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(200) NOT NULL,
    code            VARCHAR(50) UNIQUE NOT NULL,
    logo_url        VARCHAR(500),
    contact_info    JSONB DEFAULT '{}',
    status          SMALLINT DEFAULT 1,  -- 1=启用 0=停用
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 院系/二级学院
CREATE TABLE IF NOT EXISTS departments (
    id              BIGSERIAL PRIMARY KEY,
    institution_id  BIGINT NOT NULL REFERENCES institutions(id),
    parent_id       BIGINT REFERENCES departments(id),
    name            VARCHAR(100) NOT NULL,
    code            VARCHAR(50),
    sort_order      INT DEFAULT 0,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 专业
CREATE TABLE IF NOT EXISTS majors (
    id              BIGSERIAL PRIMARY KEY,
    department_id   BIGINT NOT NULL REFERENCES departments(id),
    name            VARCHAR(100) NOT NULL,
    code            VARCHAR(50),
    ai_x_direction  VARCHAR(50),  -- 智能制造/医疗健康/通用等
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 学期
CREATE TABLE IF NOT EXISTS semesters (
    id              BIGSERIAL PRIMARY KEY,
    institution_id  BIGINT NOT NULL REFERENCES institutions(id),
    name            VARCHAR(100) NOT NULL,  -- 如"2026年秋季学期"
    start_date      DATE NOT NULL,
    end_date        DATE NOT NULL,
    is_current      BOOLEAN DEFAULT FALSE,
    status          SMALLINT DEFAULT 1,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_semesters_institution ON semesters(institution_id);

-- 用户表
CREATE TABLE IF NOT EXISTS users (
    id              BIGSERIAL PRIMARY KEY,
    username        VARCHAR(50) UNIQUE NOT NULL,
    password_hash   VARCHAR(255) NOT NULL,
    real_name       VARCHAR(50) NOT NULL,
    role            VARCHAR(20) NOT NULL DEFAULT 'STUDENT',
        -- STUDENT / TEACHER / ADMIN / ACADEMIC_AFFAIRS / SUPER_ADMIN
    email           VARCHAR(100),
    phone           VARCHAR(20),
    avatar_url      VARCHAR(500),
    institution_id  BIGINT REFERENCES institutions(id),
    department_id   BIGINT REFERENCES departments(id),
    major_id        BIGINT REFERENCES majors(id),
    student_no      VARCHAR(50),  -- 学号
    teacher_no      VARCHAR(50),  -- 工号
    class_name      VARCHAR(100), -- 班级
    grade           VARCHAR(20),  -- 年级
    status          SMALLINT DEFAULT 1,  -- 1=正常 0=停用 -1=锁定
    last_login_at   TIMESTAMP,
    last_login_ip   VARCHAR(50),
    password_updated_at TIMESTAMP,
    source          VARCHAR(20) DEFAULT 'LOCAL',  -- LOCAL / LDAP / CAS
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_users_role ON users(role);
CREATE INDEX idx_users_institution ON users(institution_id);
CREATE INDEX idx_users_department ON users(department_id);
CREATE INDEX idx_users_major ON users(major_id);
CREATE INDEX idx_users_status ON users(status);

-- 角色定义表
CREATE TABLE IF NOT EXISTS roles (
    id              BIGSERIAL PRIMARY KEY,
    code            VARCHAR(30) UNIQUE NOT NULL,  -- STUDENT / TEACHER / ADMIN / ACADEMIC_AFFAIRS / SUPER_ADMIN
    name            VARCHAR(50) NOT NULL,
    description     VARCHAR(200),
    is_system       BOOLEAN DEFAULT TRUE,  -- 系统预置角色不可删除
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 权限定义表
CREATE TABLE IF NOT EXISTS permissions (
    id              BIGSERIAL PRIMARY KEY,
    code            VARCHAR(100) UNIQUE NOT NULL,  -- 如 "course:view" "course:edit" "exam:manage"
    name            VARCHAR(100) NOT NULL,
    module          VARCHAR(50) NOT NULL,  -- course / lab / exam / user / system 等
    description     VARCHAR(200),
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 角色-权限关联
CREATE TABLE IF NOT EXISTS role_permissions (
    role_id         BIGINT NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    permission_id   BIGINT NOT NULL REFERENCES permissions(id) ON DELETE CASCADE,
    PRIMARY KEY (role_id, permission_id)
);

-- 用户-角色关联（扩展角色，支持一个用户多个角色）
CREATE TABLE IF NOT EXISTS user_roles (
    user_id         BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role_id         BIGINT NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    granted_by      BIGINT REFERENCES users(id),
    granted_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, role_id)
);

-- JWT刷新令牌
CREATE TABLE IF NOT EXISTS refresh_tokens (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token           VARCHAR(500) UNIQUE NOT NULL,
    expires_at      TIMESTAMP NOT NULL,
    revoked         BOOLEAN DEFAULT FALSE,
    device_info     VARCHAR(200),
    ip_address      VARCHAR(50),
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_refresh_tokens_user ON refresh_tokens(user_id);
CREATE INDEX idx_refresh_tokens_token ON refresh_tokens(token);

-- 登录日志
CREATE TABLE IF NOT EXISTS login_logs (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT REFERENCES users(id) ON DELETE SET NULL,
    username        VARCHAR(50) NOT NULL,
    login_status    VARCHAR(20) NOT NULL,  -- SUCCESS / FAILED
    fail_reason     VARCHAR(200),
    ip_address      VARCHAR(50),
    user_agent      VARCHAR(500),
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_login_logs_user ON login_logs(user_id);
CREATE INDEX idx_login_logs_time ON login_logs(created_at);

-- 班级表
CREATE TABLE IF NOT EXISTS classes (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(100) NOT NULL,
    institution_id  BIGINT NOT NULL REFERENCES institutions(id),
    department_id   BIGINT REFERENCES departments(id),
    major_id        BIGINT REFERENCES majors(id),
    teacher_id      BIGINT REFERENCES users(id),  -- 班主任/负责教师
    semester_id     BIGINT REFERENCES semesters(id),
    invite_code     VARCHAR(20) UNIQUE,  -- 邀请码
    ai_x_direction  VARCHAR(50),  -- 班级AI+X方向
    default_model   VARCHAR(50),  -- 班级默认大模型
    student_count   INT DEFAULT 0,
    status          SMALLINT DEFAULT 1,  -- 1=进行中 0=已结课
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_classes_teacher ON classes(teacher_id);
CREATE INDEX idx_classes_semester ON classes(semester_id);
CREATE INDEX idx_classes_invite ON classes(invite_code);

-- 班级-学生关联
CREATE TABLE IF NOT EXISTS class_students (
    class_id        BIGINT NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
    student_id      BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    joined_at       TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (class_id, student_id)
);

-- 系统配置表
CREATE TABLE IF NOT EXISTS system_configs (
    id              BIGSERIAL PRIMARY KEY,
    config_key      VARCHAR(100) UNIQUE NOT NULL,
    config_value    TEXT NOT NULL,
    value_type      VARCHAR(20) DEFAULT 'STRING',  -- STRING / JSON / INT / BOOLEAN
    description     VARCHAR(300),
    editable        BOOLEAN DEFAULT TRUE,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
