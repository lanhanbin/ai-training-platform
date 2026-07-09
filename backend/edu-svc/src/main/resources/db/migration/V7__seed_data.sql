-- ============================================================
-- AI通识实训平台 — 种子数据
-- 预置角色 / 权限 / 系统配置 / 课程模板 / 模型配置 / 默认管理员
-- Flyway: V7__seed_data.sql
-- ============================================================

-- ============================================================
-- 1. 预置角色
-- ============================================================
INSERT INTO roles (code, name, description, is_system) VALUES
    ('SUPER_ADMIN',      '超级管理员', '系统最高权限，管理所有功能', TRUE),
    ('ADMIN',            '系统管理员', '管理用户、GPU资源、系统配置', TRUE),
    ('ACADEMIC_AFFAIRS', '教务管理员', '管理学期、院系、归档', TRUE),
    ('TEACHER',          '教师',       '课程编排、教学实施、成绩管理', TRUE),
    ('STUDENT',          '学生',       '学习、实验、考试', TRUE);

-- ============================================================
-- 2. 预置权限（按7大模块分组）
-- ============================================================
INSERT INTO permissions (code, name, module) VALUES
    -- 用户模块
    ('user:view',     '查看用户',     'USER'),
    ('user:create',   '创建用户',     'USER'),
    ('user:edit',     '编辑用户',     'USER'),
    ('user:delete',   '删除用户',     'USER'),
    ('user:import',   '批量导入用户', 'USER'),
    -- 课程模块
    ('course:view',   '查看课程',     'COURSE'),
    ('course:create', '创建课程',     'COURSE'),
    ('course:edit',   '编辑课程',     'COURSE'),
    ('course:delete', '删除课程',     'COURSE'),
    ('course:publish','发布课程',     'COURSE'),
    -- 实验模块
    ('lab:view',      '查看实验',     'LAB'),
    ('lab:start',     '启动实验',     'LAB'),
    ('lab:manage',    '管理实验模板', 'LAB'),
    ('lab:dataset',   '管理数据集',   'LAB'),
    -- 作业模块
    ('assignment:create', '创建作业', 'ASSIGNMENT'),
    ('assignment:submit', '提交作业', 'ASSIGNMENT'),
    ('assignment:grade',  '批改作业', 'ASSIGNMENT'),
    -- 考试模块
    ('exam:manage',   '管理考试',     'EXAM'),
    ('exam:take',     '参加考试',     'EXAM'),
    ('exam:grade',    '批改试卷',     'EXAM'),
    ('question:manage','管理题库',    'EXAM'),
    -- AI能力模块
    ('ai:chat',       '使用AI对话',   'AI'),
    ('ai:model_manage','管理模型',    'AI'),
    ('ai:prompt_manage','管理Prompt','AI'),
    ('ai:agent_create','创建智能体',  'AI'),
    -- 系统管理模块
    ('system:config',  '系统配置',    'SYSTEM'),
    ('system:audit',   '查看审计日志','SYSTEM'),
    ('system:archive', '学期归档',    'SYSTEM'),
    ('system:upgrade', '系统升级',    'SYSTEM'),
    ('system:backup',  '数据备份',    'SYSTEM');

-- ============================================================
-- 3. 角色-权限关联
-- ============================================================
-- SUPER_ADMIN: 所有权限
INSERT INTO role_permissions (role_id, permission_id)
    SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
    WHERE r.code = 'SUPER_ADMIN';

-- ADMIN: 管理权限（不含教学操作）
INSERT INTO role_permissions (role_id, permission_id)
    SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
    WHERE r.code = 'ADMIN' AND p.module IN ('USER', 'SYSTEM', 'AI');

-- ACADEMIC_AFFAIRS: 教务权限
INSERT INTO role_permissions (role_id, permission_id)
    SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
    WHERE r.code = 'ACADEMIC_AFFAIRS'
    AND p.code IN ('user:view', 'course:view', 'system:archive', 'system:config');

-- TEACHER: 教师权限
INSERT INTO role_permissions (role_id, permission_id)
    SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
    WHERE r.code = 'TEACHER'
    AND p.code IN (
        'user:view',
        'course:view', 'course:create', 'course:edit', 'course:publish',
        'lab:view', 'lab:manage', 'lab:dataset',
        'assignment:create', 'assignment:grade',
        'exam:manage', 'exam:grade', 'question:manage',
        'ai:chat', 'ai:prompt_manage', 'ai:agent_create'
    );

-- STUDENT: 学生权限
INSERT INTO role_permissions (role_id, permission_id)
    SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
    WHERE r.code = 'STUDENT'
    AND p.code IN (
        'course:view',
        'lab:view', 'lab:start',
        'assignment:submit',
        'exam:take',
        'ai:chat', 'ai:agent_create'
    );

-- ============================================================
-- 4. 预置系统配置
-- ============================================================
INSERT INTO system_configs (config_key, config_value, value_type, description) VALUES
    ('platform.name',           'AI通识实训平台',              'STRING', '平台名称'),
    ('platform.logo_url',       '',                            'STRING', '平台LOGO'),
    ('platform.theme_color',    '#6366F1',                     'STRING', '主题色'),
    ('auth.jwt.expire_minutes', '30',                          'INT',    'Access Token过期时间（分钟）'),
    ('auth.jwt.refresh_days',   '7',                           'INT',    'Refresh Token过期时间（天）'),
    ('auth.max_login_attempts', '5',                           'INT',    '登录最大尝试次数'),
    ('auth.lockout_minutes',    '30',                          'INT',    '账户锁定时间（分钟）'),
    ('lab.default_timeout',     '7200',                        'INT',    '实验默认超时（秒）'),
    ('lab.max_concurrent',      '50',                          'INT',    '单用户最大并行实验数'),
    ('lab.container_idle_sec',  '1800',                        'INT',    '容器空闲回收时间（秒）'),
    ('gpu.alert.utilization',   '90',                          'INT',    'GPU利用率告警阈值（%）'),
    ('gpu.alert.temperature',   '85',                          'INT',    'GPU温度告警阈值（℃）'),
    ('gpu.alert.memory',        '95',                          'INT',    'GPU显存告警阈值（%）'),
    ('ai.default_model',        'qwen2.5-72b',                 'STRING', '默认大模型'),
    ('ai.stream_chunk_size',    '100',                         'INT',    '流式输出块大小'),
    ('report.similarity_threshold', '70',                      'INT',    '实验报告查重阈值（%）'),
    ('archive.auto_trigger',    'SEMESTER_END',                'STRING', '自动归档触发事件'),
    ('backup.retention_days',   '90',                          'INT',    '备份保留天数');

-- ============================================================
-- 5. 预置GPU厂商Docker镜像映射
-- ============================================================
INSERT INTO gpu_image_mappings (base_image, gpu_vendor, vendor_image) VALUES
    ('aitp/jupyter-python:latest',     'NVIDIA',    'aitp/jupyter-python:cuda12'),
    ('aitp/jupyter-python:latest',     'ASCEND',    'aitp/jupyter-python:cann8'),
    ('aitp/jupyter-python:latest',     'BIREN',     'aitp/jupyter-python:supa2'),
    ('aitp/jupyter-python:latest',     'CAMBRICON', 'aitp/jupyter-python:neuware3'),
    ('aitp/tensorflow-lab:latest',     'NVIDIA',    'aitp/tensorflow-lab:cuda12'),
    ('aitp/tensorflow-lab:latest',     'ASCEND',    'aitp/tensorflow-lab:cann8'),
    ('aitp/vllm-server:latest',        'NVIDIA',    'aitp/vllm-server:cuda12'),
    ('aitp/vllm-server:latest',        'ASCEND',    'aitp/vllm-server:cann8');

-- ============================================================
-- 6. 预置容器模板
-- ============================================================
INSERT INTO container_templates (template_name, docker_image, description, cpu_cores, memory_mb, gpu_memory_mb, storage_mb) VALUES
    ('Jupyter-Python基础',    'aitp/jupyter-python:latest',   'Python基础编程环境，含numpy/pandas/matplotlib',    1.0,  512,   0,   1024),
    ('Jupyter-Python数据科学', 'aitp/jupyter-datascience:latest', '含sklearn/pytorch/transformers',             2.0, 2048,  4096, 4096),
    ('TensorFlow实验',        'aitp/tensorflow-lab:latest',   'TensorFlow 2.x实验环境',                         2.0, 2048,  4096, 4096),
    ('零代码实验Web终端',      'aitp/zerocode-vnc:latest',     '基于VNC的零代码图形化实验环境',                  1.0, 1024,   0,   2048),
    ('vLLM推理服务',           'aitp/vllm-server:latest',      'vLLM推理服务器',                                4.0, 8192, 16384, 8192),
    ('代码评测沙箱',           'aitp/code-sandbox:latest',     '隔离的Python代码执行沙箱',                       0.5,  256,   0,    512);

-- ============================================================
-- 7. 模型路由策略预置
-- ============================================================
-- 注意：model_instances 需在运行时通过管理端部署后自动创建
-- 这里仅预置策略模板，运行时通过 instance_id 绑定
-- 以下为示例参考（实际ID需部署后动态替换）

-- ============================================================
-- 8. AI助教预置Prompt模板
-- ============================================================
INSERT INTO prompt_templates (template_name, category, system_prompt, user_prompt_template, variables, visibility) VALUES
    (
        'Python代码调试助手',
        'CODE_HELP',
        '你是一位耐心的Python编程助教，专门帮助职业院校学生学习Python。回复原则：1)不要直接给出答案；2)先用苏格拉底式提问引导学生思考；3)指出代码中的具体行和问题类型(SyntaxError/NameError/逻辑错误)；4)用日常生活类比解释抽象概念；5)鼓励学生自己尝试修改。',
        '我在做 {{experiment_name}} 实验时遇到了问题。\n\n我的代码如下：\n```python\n{{student_code}}\n```\n\n错误信息：{{error_message}}',
        '[{"name":"experiment_name","type":"text","default":"Python初识"},{"name":"student_code","type":"textarea","default":""},{"name":"error_message","type":"textarea","default":""}]',
        'PUBLIC'
    ),
    (
        '实验报告生成辅助',
        'REPORT_GEN',
        '你是一位实验报告写作指导老师。帮助学生完善实验报告，关注：结构完整性、专业术语准确性、实验数据解读、结论的合理推导。评分维度：完整性(40%)、过程描述(30%)、分析讨论(20%)、规范性(10%)。',
        '请根据以下实验记录，帮我生成实验报告的{{section_name}}部分：\n\n实验名称：{{experiment_title}}\n实验参数：{{params}}\n实验结果：{{results}}\n我的初步想法：{{student_notes}}',
        '[{"name":"section_name","type":"dropdown","default":"实验过程"},{"name":"experiment_title","type":"text","default":""},{"name":"params","type":"textarea","default":""},{"name":"results","type":"textarea","default":""},{"name":"student_notes","type":"textarea","default":""}]',
        'PUBLIC'
    ),
    (
        'AI概念讲解助手',
        'GENERAL',
        '你是一位AI通识教育讲师，面向职业院校非计算机专业学生。讲解原则：1)先用一句话概括核心概念；2)用生活中的例子类比（如快递分拣类比神经网络）；3)可视化描述帮助想象；4)控制在200字以内；5)最后加一个关键点记忆口诀。',
        '请用通俗易懂的方式讲解：{{concept}}',
        '[{"name":"concept","type":"text","default":"什么是机器学习"}]',
        'PUBLIC'
    );
