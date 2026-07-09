-- ============================================================
-- AI通识实训平台 — 评测服务数据 (eval-svc)
-- 代码评测 / 成绩统计 / 学情分析 / 预警推荐
-- Flyway: V5__eval_schema.sql
-- ============================================================

-- 代码评测记录
CREATE TABLE IF NOT EXISTS code_evaluations (
    id              BIGSERIAL PRIMARY KEY,
    experiment_instance_id BIGINT NOT NULL,
    user_id         BIGINT NOT NULL,
    source_code     TEXT NOT NULL,
    language        VARCHAR(20) DEFAULT 'PYTHON',
    test_results    JSONB,  -- [{"test_case":"test1","passed":true,"output":"...","expected":"...","duration_ms":45}]
    passed_count    INT DEFAULT 0,
    total_count     INT DEFAULT 0,
    score           DECIMAL(5,1),
    error_message   TEXT,
    execution_time_ms INT,
    attempt         INT DEFAULT 1,
    status          VARCHAR(20) DEFAULT 'COMPLETED',  -- COMPLETED / TIMEOUT / RUNTIME_ERROR
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_ce_instance ON code_evaluations(experiment_instance_id);
CREATE INDEX idx_ce_user ON code_evaluations(user_id);

-- AI辅助批改记录
CREATE TABLE IF NOT EXISTS ai_grading_records (
    id              BIGSERIAL PRIMARY KEY,
    target_type     VARCHAR(30) NOT NULL,  -- EXPERIMENT_REPORT / ASSIGNMENT / EXAM_ESSAY / PROJECT
    target_id       BIGINT NOT NULL,
    user_id         BIGINT NOT NULL,
    model_id        BIGINT,
    total_score     DECIMAL(5,1),
    dimension_scores JSONB,  -- [{"dim":"完整性","score":85,"comment":"..."}]
    ai_comment      TEXT,
    ai_raw_response TEXT,  -- AI原始返回
    confidence      DECIMAL(5,2),  -- AI评分置信度
    human_adjusted  BOOLEAN DEFAULT FALSE,  -- 是否人工调整
    human_score     DECIMAL(5,1),
    human_comment   TEXT,
    graded_by       BIGINT,  -- 人工评分者
    status          VARCHAR(20) DEFAULT 'COMPLETED',
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_agr_target ON ai_grading_records(target_type, target_id);
CREATE INDEX idx_agr_user ON ai_grading_records(user_id);

-- 实验报告查重记录
CREATE TABLE IF NOT EXISTS report_similarity (
    id              BIGSERIAL PRIMARY KEY,
    report_a_id     BIGINT NOT NULL,
    report_b_id     BIGINT NOT NULL,
    similarity      DECIMAL(5,2) NOT NULL,  -- 相似度 0~100
    overlap_chunks  JSONB,  -- 重叠段落信息
    checked_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(report_a_id, report_b_id)
);

-- ============================================================
-- 成绩统计
-- ============================================================

-- 成绩记录（聚合表）
CREATE TABLE IF NOT EXISTS grade_records (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL,
    course_id       BIGINT NOT NULL,
    class_id        BIGINT,
    semester_id     BIGINT,
    category        VARCHAR(30) NOT NULL,  -- EXPERIMENT / ASSIGNMENT / EXAM / PROJECT / ATTENDANCE
    source_id       BIGINT NOT NULL,  -- 关联实验/作业/考试ID
    source_title    VARCHAR(200),    -- 冗余字段，方便查询
    score           DECIMAL(5,1) NOT NULL,
    max_score       DECIMAL(5,1) NOT NULL DEFAULT 100,
    weight          DECIMAL(5,2) DEFAULT 100,  -- 在总评中的权重
    ai_graded       BOOLEAN DEFAULT FALSE,
    graded_by       BIGINT,
    graded_at       TIMESTAMP,
    comment         TEXT,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(user_id, source_id, category)
);
CREATE INDEX idx_gr_user ON grade_records(user_id);
CREATE INDEX idx_gr_course ON grade_records(course_id);
CREATE INDEX idx_gr_class ON grade_records(class_id);
CREATE INDEX idx_gr_category ON grade_records(category);

-- 课程总评
CREATE TABLE IF NOT EXISTS course_final_grades (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL,
    course_id       BIGINT NOT NULL,
    class_id        BIGINT,
    total_score     DECIMAL(6,2),
    grade_letter    VARCHAR(5),  -- A+/A/B+/B/C/D/F
    rank_in_class   INT,
    total_students  INT,
    experiment_avg  DECIMAL(5,2),  -- 实验平均分
    assignment_avg  DECIMAL(5,2),  -- 作业平均分
    exam_score      DECIMAL(5,2),  -- 考试分数
    calculated_at   TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(user_id, course_id, class_id)
);
CREATE INDEX idx_cfg_course ON course_final_grades(course_id);
CREATE INDEX idx_cfg_class ON course_final_grades(class_id);

-- Excel导出记录
CREATE TABLE IF NOT EXISTS grade_export_logs (
    id              BIGSERIAL PRIMARY KEY,
    course_id       BIGINT,
    class_id        BIGINT,
    exported_by     BIGINT,
    export_type     VARCHAR(20),  -- COURSE / CLASS / STUDENT
    export_format   VARCHAR(10) DEFAULT 'XLSX',
    file_url        VARCHAR(500),
    row_count       INT DEFAULT 0,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- ============================================================
-- 学情分析
-- ============================================================

-- 知识点掌握度矩阵
CREATE TABLE IF NOT EXISTS knowledge_mastery (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL,
    kp_id           BIGINT NOT NULL,
    mastery_level   DECIMAL(5,2) DEFAULT 0,  -- 0~100
    data_sources    JSONB DEFAULT '[]',  -- 评估来源 [{"type":"quiz","score":80},{"type":"lab","score":90}]
    last_updated    TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(user_id, kp_id)
);
CREATE INDEX idx_km_user ON knowledge_mastery(user_id);

-- 学生行为分析
CREATE TABLE IF NOT EXISTS learning_behaviors (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL,
    course_id       BIGINT NOT NULL,
    stat_date       DATE NOT NULL,
    online_minutes  INT DEFAULT 0,
    active_interactions INT DEFAULT 0,  -- 主动交互次数
    questions_asked INT DEFAULT 0,      -- 向AI助教提问次数
    experiments_completed INT DEFAULT 0,
    login_count     INT DEFAULT 0,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(user_id, course_id, stat_date)
);
CREATE INDEX idx_lb_user ON learning_behaviors(user_id);
CREATE INDEX idx_lb_date ON learning_behaviors(stat_date);

-- 学困生预警
CREATE TABLE IF NOT EXISTS learning_alerts (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL,
    course_id       BIGINT NOT NULL,
    alert_type      VARCHAR(30) NOT NULL,  -- PROGRESS_LAGGING / INACTIVE / LOW_SCORE / MULTIPLE_FAILURES
    alert_level     VARCHAR(10) DEFAULT 'WARNING',  -- INFO / WARNING / CRITICAL
    alert_detail    JSONB,
    is_resolved     BOOLEAN DEFAULT FALSE,
    resolved_by     BIGINT,
    resolved_at     TIMESTAMP,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_la_user ON learning_alerts(user_id);
CREATE INDEX idx_la_course ON learning_alerts(course_id);
CREATE INDEX idx_la_resolved ON learning_alerts(is_resolved);
