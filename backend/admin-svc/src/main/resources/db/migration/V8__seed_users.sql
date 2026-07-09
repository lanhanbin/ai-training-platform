-- ============================================================
-- V8: 预置用户 — 默认管理员/教师/学生账号
-- 密码使用 BCrypt 加密
-- ============================================================

-- BCrypt 哈希说明 (cost=10):
--   admin123   → $2a$10$rPzhB4IFOx4.jwBKtQJ9gOba.hYcZvLQO3GdsFPomY6DZWTpNn1s2
--   teacher123 → $2a$10$ZFwRGNsnJhGxP2VQONB5bejqDj6pPQKLBNokZDKPljB5hG6XTf3Ja
--   student123 → $2a$10$MjcQkz9xX5WFLoozUqXkNe7hRLwqJGGkANLDGjXFpNCnD3H4jGBsW

-- 默认超级管理员
INSERT INTO users (id, username, password_hash, real_name, role, email, status, source)
VALUES ('u-admin-001', 'admin',
        '$2a$10$rPzhB4IFOx4.jwBKtQJ9gOba.hYcZvLQO3GdsFPomY6DZWTpNn1s2',
        '系统管理员', 'SUPER_ADMIN', 'admin@aitp.local', 1, 'LOCAL')
ON CONFLICT (username) DO NOTHING;

-- 默认教师
INSERT INTO users (id, username, password_hash, real_name, role, email, status, source)
VALUES ('u-teacher-001', 'teacher001',
        '$2a$10$ZFwRGNsnJhGxP2VQONB5bejqDj6pPQKLBNokZDKPljB5hG6XTf3Ja',
        '张老师', 'TEACHER', 'teacher001@aitp.local', 1, 'LOCAL')
ON CONFLICT (username) DO NOTHING;

-- 默认学生
INSERT INTO users (id, username, password_hash, real_name, role, email, status, source,
                   student_no, class_name, grade)
VALUES ('u-student-001', 'student001',
        '$2a$10$MjcQkz9xX5WFLoozUqXkNe7hRLwqJGGkANLDGjXFpNCnD3H4jGBsW',
        '李同学', 'STUDENT', 'student001@aitp.local', 1, 'LOCAL',
        'S2024001', 'AI通识1班', '2024')
ON CONFLICT (username) DO NOTHING;

-- 默认教务管理员
INSERT INTO users (id, username, password_hash, real_name, role, email, status, source)
VALUES ('u-academic-001', 'academic001',
        '$2a$10$rPzhB4IFOx4.jwBKtQJ9gOba.hYcZvLQO3GdsFPomY6DZWTpNn1s2',
        '王教务', 'ACADEMIC_AFFAIRS', 'academic001@aitp.local', 1, 'LOCAL')
ON CONFLICT (username) DO NOTHING;
