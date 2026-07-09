-- ============================================================
-- AI通识实训平台 — 实训服务表 (lab-svc)
-- 实验定义 / 容器环境 / 数据集 / 实验报告 / 资源配额
-- Flyway: V3__lab_schema.sql
-- ============================================================

-- 实验模板（定义实验的元数据）
CREATE TABLE IF NOT EXISTS experiments (
    id              BIGSERIAL PRIMARY KEY,
    title           VARCHAR(200) NOT NULL,
    description     TEXT,
    module          VARCHAR(50) NOT NULL,  -- 对应六大模块：AI_COGNITION/DATA_PYTHON/ML_INTRO/DL_INTRO/AIGC_LLM/AI_PLUS_X
    lab_type        VARCHAR(20) NOT NULL,  -- ZERO_CODE / LOW_CODE
    difficulty      VARCHAR(20) DEFAULT 'BEGINNER',
    estimated_minutes INT DEFAULT 90,
    experiment_image VARCHAR(200),  -- 实验容器镜像
    guide_content   TEXT,  -- 实验指导书（Markdown）
    default_params  JSONB DEFAULT '{}',  -- 默认参数配置
    gpu_required    BOOLEAN DEFAULT FALSE,
    gpu_memory_mb   INT DEFAULT 0,  -- 所需显存
    cpu_cores       DECIMAL(3,1) DEFAULT 1.0,
    memory_mb       INT DEFAULT 512,
    storage_mb      INT DEFAULT 1024,
    timeout_seconds INT DEFAULT 7200,  -- 实验超时时间
    max_retries     INT DEFAULT 0,  -- 允许重试次数
    status          SMALLINT DEFAULT 1,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_exp_module ON experiments(module);
CREATE INDEX idx_exp_type ON experiments(lab_type);

-- 实验参数定义（可调节参数，用于零代码实验）
CREATE TABLE IF NOT EXISTS experiment_params (
    id              BIGSERIAL PRIMARY KEY,
    experiment_id   BIGINT NOT NULL REFERENCES experiments(id) ON DELETE CASCADE,
    param_key       VARCHAR(50) NOT NULL,
    param_label     VARCHAR(100) NOT NULL,  -- 显示名称
    param_type      VARCHAR(20) NOT NULL,  -- SLIDER / DROPDOWN / TOGGLE / INPUT / UPLOAD
    default_value   VARCHAR(200),
    min_value       VARCHAR(50),
    max_value       VARCHAR(50),
    step            VARCHAR(50),
    options         JSONB,  -- 下拉选项 [{"label":"xx","value":"yy"}]
    unit            VARCHAR(20),  -- 单位
    description     VARCHAR(300),
    sort_order      INT DEFAULT 0
);
CREATE INDEX idx_ep_exp ON experiment_params(experiment_id);

-- 评测规则定义
CREATE TABLE IF NOT EXISTS eval_rules (
    id              BIGSERIAL PRIMARY KEY,
    experiment_id   BIGINT NOT NULL REFERENCES experiments(id) ON DELETE CASCADE,
    rule_name       VARCHAR(100) NOT NULL,
    rule_type       VARCHAR(30) NOT NULL,
        -- CODE_OUTPUT=代码输出匹配 / PARAM_VALUE=参数值判断 / REPORT_COMPLETENESS=报告完整度
        -- REPORT_QUALITY=报告质量(AI) / CUSTOM_SCRIPT=自定义脚本
    weight          DECIMAL(5,2) NOT NULL,  -- 权重 0~100
    config          JSONB NOT NULL,  -- 评测配置
        -- CODE_OUTPUT: {"test_cases": [{"input":"","expected":""}]}
        -- PARAM_VALUE:  {"expected_params": {"learning_rate": 0.01}}
        -- REPORT_COMPLETENESS: {"required_sections": ["intro","method","result"]}
    sort_order      INT DEFAULT 0,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_er_exp ON eval_rules(experiment_id);

-- 实验报告模板
CREATE TABLE IF NOT EXISTS report_templates (
    id              BIGSERIAL PRIMARY KEY,
    experiment_id   BIGINT NOT NULL REFERENCES experiments(id) ON DELETE CASCADE,
    title           VARCHAR(200),
    template_text   TEXT NOT NULL,  -- Markdown模板（含占位符）
    required_sections JSONB,  -- ["实验目的","实验过程","实验结果","分析与讨论"]
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- ============================================================
-- 实验实例（学生启动的实验运行时记录）
-- ============================================================

CREATE TABLE IF NOT EXISTS experiment_instances (
    id              BIGSERIAL PRIMARY KEY,
    experiment_id   BIGINT NOT NULL REFERENCES experiments(id),
    user_id         BIGINT NOT NULL REFERENCES users(id),
    class_id        BIGINT REFERENCES classes(id),
    course_id       BIGINT NOT NULL,
    section_id      BIGINT,
    status          VARCHAR(20) DEFAULT 'NOT_STARTED',
        -- NOT_STARTED / RUNNING / PAUSED / COMPLETED / TIMEOUT / ERROR
    container_id    VARCHAR(100),  -- K8s Pod名称
    container_ip    VARCHAR(50),
    container_port  INT,
    gpu_node        VARCHAR(100),  -- 分配的GPU节点
    gpu_vendor      VARCHAR(50),   -- 使用的GPU厂商
    current_params  JSONB DEFAULT '{}',  -- 当前参数快照
    started_at      TIMESTAMP,
    completed_at    TIMESTAMP,
    time_spent      INT DEFAULT 0,  -- 已用时间（秒）
    retry_count     INT DEFAULT 0,
    score           DECIMAL(5,1),
    ai_feedback     TEXT,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_ei_user ON experiment_instances(user_id);
CREATE INDEX idx_ei_exp ON experiment_instances(experiment_id);
CREATE INDEX idx_ei_status ON experiment_instances(status);
CREATE INDEX idx_ei_course ON experiment_instances(course_id);

-- 实验操作日志（用于AI助教上下文和回放）
CREATE TABLE IF NOT EXISTS experiment_actions (
    id              BIGSERIAL PRIMARY KEY,
    instance_id     BIGINT NOT NULL REFERENCES experiment_instances(id) ON DELETE CASCADE,
    action_type     VARCHAR(30) NOT NULL,
        -- PARAM_CHANGE / CODE_EXECUTE / MODEL_INFER / IMAGE_UPLOAD / VISIT_HELP / ERROR_OCCURRED
    action_data     JSONB,
    timestamp       TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_ea_instance ON experiment_actions(instance_id);

-- ============================================================
-- 数据集管理
-- ============================================================

CREATE TABLE IF NOT EXISTS datasets (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(200) NOT NULL,
    description     TEXT,
    dataset_type    VARCHAR(30) NOT NULL,  -- IMAGE / TEXT / TABULAR / AUDIO / VIDEO
    storage_path    VARCHAR(500) NOT NULL,  -- MinIO路径
    file_count      INT DEFAULT 0,
    total_size_mb   DECIMAL(10,2) DEFAULT 0,
    uploader_id     BIGINT REFERENCES users(id),
    experiment_id   BIGINT REFERENCES experiments(id),
    visibility      VARCHAR(20) DEFAULT 'COURSE',  -- PRIVATE / COURSE / PUBLIC
    tags            JSONB DEFAULT '[]',
    status          SMALLINT DEFAULT 1,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_ds_exp ON datasets(experiment_id);
CREATE INDEX idx_ds_type ON datasets(dataset_type);

-- 数据集版本
CREATE TABLE IF NOT EXISTS dataset_versions (
    id              BIGSERIAL PRIMARY KEY,
    dataset_id      BIGINT NOT NULL REFERENCES datasets(id) ON DELETE CASCADE,
    version         INT NOT NULL,
    changelog       TEXT,
    storage_path    VARCHAR(500) NOT NULL,
    file_count      INT DEFAULT 0,
    total_size_mb   DECIMAL(10,2) DEFAULT 0,
    created_by      BIGINT REFERENCES users(id),
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(dataset_id, version)
);

-- ============================================================
-- 实验报告提交
-- ============================================================

CREATE TABLE IF NOT EXISTS experiment_reports (
    id              BIGSERIAL PRIMARY KEY,
    instance_id     BIGINT NOT NULL REFERENCES experiment_instances(id),
    user_id         BIGINT NOT NULL REFERENCES users(id),
    experiment_id   BIGINT NOT NULL REFERENCES experiments(id),
    content         TEXT NOT NULL,  -- Markdown内容
    screenshot_urls JSONB DEFAULT '[]',
    attachment_urls JSONB DEFAULT '[]',
    word_count      INT DEFAULT 0,
    status          VARCHAR(20) DEFAULT 'DRAFT',  -- DRAFT / SUBMITTED / GRADED
    submitted_at    TIMESTAMP,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_rep_instance ON experiment_reports(instance_id);
CREATE INDEX idx_rep_user ON experiment_reports(user_id);

-- ============================================================
-- 资源配额与容器模板
-- ============================================================

CREATE TABLE IF NOT EXISTS container_templates (
    id              BIGSERIAL PRIMARY KEY,
    template_name   VARCHAR(100) NOT NULL,
    docker_image    VARCHAR(300) NOT NULL,
    description     TEXT,
    gpu_vendor      VARCHAR(50),  -- 对应GPU厂商（NULL=通用）
    cpu_cores       DECIMAL(3,1) DEFAULT 1.0,
    memory_mb       INT DEFAULT 512,
    gpu_memory_mb   INT DEFAULT 0,
    storage_mb      INT DEFAULT 1024,
    env_vars        JSONB DEFAULT '{}',
    mount_paths     JSONB DEFAULT '[]',
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- GPU厂商镜像映射表
CREATE TABLE IF NOT EXISTS gpu_image_mappings (
    id              BIGSERIAL PRIMARY KEY,
    base_image      VARCHAR(300) NOT NULL,  -- 通用镜像
    gpu_vendor      VARCHAR(50) NOT NULL,   -- ASCEND / BIREN / CAMBRICON / NVIDIA
    vendor_image    VARCHAR(300) NOT NULL,  -- 厂商定制镜像
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(base_image, gpu_vendor)
);
