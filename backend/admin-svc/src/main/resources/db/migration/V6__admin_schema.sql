-- ============================================================
-- AI通识实训平台 — 管理服务数据 (admin-svc)
-- GPU资源监控 / 操作审计 / 学期归档 / 升级备份
-- Flyway: V6__admin_schema.sql
-- ============================================================

-- ============================================================
-- GPU资源管理
-- ============================================================

-- GPU服务器/节点
CREATE TABLE IF NOT EXISTS gpu_nodes (
    id              BIGSERIAL PRIMARY KEY,
    node_name       VARCHAR(100) UNIQUE NOT NULL,
    host_ip         VARCHAR(50) NOT NULL,
    gpu_vendor      VARCHAR(30) NOT NULL,  -- ASCEND / BIREN / CAMBRICON / NVIDIA
    gpu_model       VARCHAR(50) NOT NULL,  -- Ascend 910B / BR100 / MLU370 / A100
    gpu_count       INT NOT NULL,
    total_memory_gb DECIMAL(8,2) NOT NULL,
    driver_version  VARCHAR(50),
    cuda_version    VARCHAR(50),  -- CUDA/CANN/SUPA/Neuware版本
    status          VARCHAR(20) DEFAULT 'ONLINE',  -- ONLINE / OFFLINE / MAINTENANCE / ERROR
    rack_location   VARCHAR(100),
    last_heartbeat  TIMESTAMP,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_gn_status ON gpu_nodes(status);
CREATE INDEX idx_gn_vendor ON gpu_nodes(gpu_vendor);

-- GPU资源监控快照（时序数据，可用于Prometheus替代或补充）
CREATE TABLE IF NOT EXISTS gpu_metrics (
    id              BIGSERIAL PRIMARY KEY,
    node_id         BIGINT NOT NULL REFERENCES gpu_nodes(id) ON DELETE CASCADE,
    gpu_index       INT NOT NULL,  -- 该节点上的第几块GPU
    utilization_pct DECIMAL(5,2),
    memory_used_mb  DECIMAL(10,2),
    memory_total_mb DECIMAL(10,2),
    temperature_c   DECIMAL(5,1),
    power_watt      DECIMAL(8,2),
    processes_count INT DEFAULT 0,
    error_count     INT DEFAULT 0,
    recorded_at     TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_gm_node ON gpu_metrics(node_id);
CREATE INDEX idx_gm_time ON gpu_metrics(recorded_at);

-- GPU故障/迁移记录
CREATE TABLE IF NOT EXISTS gpu_failures (
    id              BIGSERIAL PRIMARY KEY,
    node_id         BIGINT NOT NULL REFERENCES gpu_nodes(id),
    gpu_index       INT,
    failure_type    VARCHAR(50) NOT NULL,  -- HARDWARE_ERROR / THERMAL / MEMORY_ECC / DRIVER_CRASH
    description     TEXT,
    affected_containers JSONB DEFAULT '[]',
    auto_migrated   BOOLEAN DEFAULT FALSE,
    migration_target_node BIGINT REFERENCES gpu_nodes(id),
    resolved        BOOLEAN DEFAULT FALSE,
    resolved_at     TIMESTAMP,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_gf_node ON gpu_failures(node_id);

-- ============================================================
-- 操作审计
-- ============================================================

-- 操作日志
CREATE TABLE IF NOT EXISTS audit_logs (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT,
    username        VARCHAR(50),
    user_role       VARCHAR(20),
    action          VARCHAR(100) NOT NULL,  -- 操作动作：USER_CREATE / COURSE_DELETE / GPU_OFFLINE ...
    module          VARCHAR(50),            -- 操作模块
    target_type     VARCHAR(50),            -- 操作对象类型
    target_id       BIGINT,
    detail          JSONB DEFAULT '{}',     -- 操作详情
    ip_address      VARCHAR(50),
    user_agent      VARCHAR(500),
    result          VARCHAR(20) DEFAULT 'SUCCESS',  -- SUCCESS / FAILED
    error_message   TEXT,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_audit_user ON audit_logs(user_id);
CREATE INDEX idx_audit_action ON audit_logs(action);
CREATE INDEX idx_audit_time ON audit_logs(created_at);
CREATE INDEX idx_audit_module ON audit_logs(module);

-- 异常登录告警
CREATE TABLE IF NOT EXISTS security_alerts (
    id              BIGSERIAL PRIMARY KEY,
    alert_type      VARCHAR(50) NOT NULL,  -- UNUSUAL_LOGIN / IP_CHANGE / BRUTE_FORCE / PERMISSION_ESCALATION
    user_id         BIGINT,
    severity        VARCHAR(10) DEFAULT 'MEDIUM',  -- LOW / MEDIUM / HIGH / CRITICAL
    description     TEXT,
    detail          JSONB,
    is_handled      BOOLEAN DEFAULT FALSE,
    handled_by      BIGINT,
    handled_at      TIMESTAMP,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_sa_user ON security_alerts(user_id);
CREATE INDEX idx_sa_handled ON security_alerts(is_handled);

-- ============================================================
-- 学期归档
-- ============================================================

CREATE TABLE IF NOT EXISTS semester_archives (
    id              BIGSERIAL PRIMARY KEY,
    semester_id     BIGINT NOT NULL,
    course_id       BIGINT,
    class_id        BIGINT,
    archive_data    JSONB NOT NULL,  -- 完整归档数据（课程/成绩/实验/报告）
    data_size_mb    DECIMAL(8,2),
    storage_path    VARCHAR(500),
    archived_by     BIGINT,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(semester_id, course_id, class_id)
);

-- 归档策略配置
CREATE TABLE IF NOT EXISTS archive_policies (
    id              BIGSERIAL PRIMARY KEY,
    policy_name     VARCHAR(100) NOT NULL,
    trigger_event   VARCHAR(30) NOT NULL,  -- SEMESTER_END / MANUAL / SCHEDULED
    cron_expression VARCHAR(100),
    retention_days  INT DEFAULT 365,  -- 保留天数
    storage_location VARCHAR(300),
    is_active       BOOLEAN DEFAULT TRUE,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- ============================================================
-- 数据备份
-- ============================================================

CREATE TABLE IF NOT EXISTS backup_records (
    id              BIGSERIAL PRIMARY KEY,
    backup_type     VARCHAR(20) NOT NULL,  -- FULL / INCREMENTAL / CONFIG_ONLY
    backup_scope    VARCHAR(50),           -- DATABASE / FILES / MODELS / ALL
    file_path       VARCHAR(500),
    file_size_mb    DECIMAL(10,2),
    status          VARCHAR(20) DEFAULT 'RUNNING',  -- RUNNING / SUCCESS / FAILED
    error_message   TEXT,
    created_by      BIGINT,
    started_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    completed_at    TIMESTAMP
);
CREATE INDEX idx_br_type ON backup_records(backup_type);
CREATE INDEX idx_br_time ON backup_records(started_at);

-- ============================================================
-- 系统升级记录
-- ============================================================

CREATE TABLE IF NOT EXISTS system_upgrades (
    id              BIGSERIAL PRIMARY KEY,
    from_version    VARCHAR(30) NOT NULL,
    to_version      VARCHAR(30) NOT NULL,
    description     TEXT,
    changelog       JSONB DEFAULT '[]',
    is_major        BOOLEAN DEFAULT FALSE,
    executed_by     BIGINT,
    duration_minutes INT,
    status          VARCHAR(20) DEFAULT 'PENDING',  -- PENDING / RUNNING / SUCCESS / ROLLED_BACK
    rollback_to     VARCHAR(30),
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    completed_at    TIMESTAMP
);
