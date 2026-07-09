-- ============================================================
-- AI通识实训平台 — AI能力服务数据 (ai-svc)
-- Postgres: 持久化配置  /  Redis: 缓存/会话  /  Milvus: 向量存储
-- Flyway: V4__ai_schema.sql
-- ============================================================

-- ============================================================
-- 大模型管理
-- ============================================================

-- 模型厂商/来源
CREATE TABLE IF NOT EXISTS model_providers (
    id              BIGSERIAL PRIMARY KEY,
    provider_code   VARCHAR(30) UNIQUE NOT NULL,  -- DEEPSEEK / QWEN / CHATGLM / OPENAI
    provider_name   VARCHAR(100) NOT NULL,
    description     TEXT,
    is_active       BOOLEAN DEFAULT TRUE,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 模型实例（已部署在服务器上的具体模型）
CREATE TABLE IF NOT EXISTS model_instances (
    id              BIGSERIAL PRIMARY KEY,
    provider_id     BIGINT NOT NULL REFERENCES model_providers(id),
    model_name      VARCHAR(100) NOT NULL,   -- deepseek-v2-chat / qwen2.5-72b / chatglm3-6b
    display_name    VARCHAR(200),            -- 前端展示名称
    version         VARCHAR(50),
    endpoint_url    VARCHAR(500) NOT NULL,   -- API端点
    model_size      VARCHAR(20),             -- 7B / 13B / 72B
    gpu_required    BOOLEAN DEFAULT TRUE,
    gpu_memory_gb   DECIMAL(5,1) DEFAULT 0,
    max_tokens      INT DEFAULT 4096,
    temperature     DECIMAL(3,2) DEFAULT 0.7,
    status          VARCHAR(20) DEFAULT 'OFFLINE',  -- ONLINE / OFFLINE / LOADING / ERROR
    health_check_url VARCHAR(500),
    last_health_check TIMESTAMP,
    supported_tasks JSONB DEFAULT '[]',  -- ["chat","code","generate","classify"]
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_mi_provider ON model_instances(provider_id);
CREATE INDEX idx_mi_status ON model_instances(status);

-- 模型路由策略
CREATE TABLE IF NOT EXISTS model_routing_rules (
    id              BIGSERIAL PRIMARY KEY,
    rule_name       VARCHAR(100) NOT NULL,
    task_type       VARCHAR(50) NOT NULL,  -- CODE / CHAT / CHINESE / REASONING / GENERATE / CLASSIFY
    primary_model_id BIGINT NOT NULL REFERENCES model_instances(id),
    fallback_model_id BIGINT REFERENCES model_instances(id),
    priority        INT DEFAULT 0,
    max_concurrent  INT DEFAULT 10,
    timeout_ms      INT DEFAULT 30000,
    is_active       BOOLEAN DEFAULT TRUE,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- ============================================================
-- 对话管理
-- ============================================================

-- 对话会话
CREATE TABLE IF NOT EXISTS chat_sessions (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL,
    title           VARCHAR(200) DEFAULT '新对话',
    model_ids       JSONB DEFAULT '[]',  -- 关联的模型ID列表（支持多模型对比）
    session_type    VARCHAR(30) DEFAULT 'FREE_CHAT',
        -- FREE_CHAT / EXPERIMENT / AI_ASSISTANT / AGENT_TEST / MODEL_COMPARE
    experiment_instance_id BIGINT,  -- 关联实验实例（用于AI助教上下文）
    context_system_prompt TEXT,
    total_messages  INT DEFAULT 0,
    total_tokens    BIGINT DEFAULT 0,
    status          VARCHAR(20) DEFAULT 'ACTIVE',  -- ACTIVE / ARCHIVED
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_cs_user ON chat_sessions(user_id);
CREATE INDEX idx_cs_type ON chat_sessions(session_type);

-- 对话消息
CREATE TABLE IF NOT EXISTS chat_messages (
    id              BIGSERIAL PRIMARY KEY,
    session_id      BIGINT NOT NULL REFERENCES chat_sessions(id) ON DELETE CASCADE,
    role            VARCHAR(20) NOT NULL,  -- USER / ASSISTANT / SYSTEM / TOOL
    model_id        BIGINT REFERENCES model_instances(id),  -- 针对多模型对比场景
    content         TEXT NOT NULL,
    token_count     INT DEFAULT 0,
    response_time_ms INT,  -- 模型响应耗时
    reasoning_content TEXT,  -- 推理过程内容（DeepSeek R1等）
    metadata        JSONB DEFAULT '{}',  -- tool_calls等扩展信息
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_cm_session ON chat_messages(session_id);
CREATE INDEX idx_cm_created ON chat_messages(created_at);

-- ============================================================
-- Prompt管理
-- ============================================================

-- Prompt模板库
CREATE TABLE IF NOT EXISTS prompt_templates (
    id              BIGSERIAL PRIMARY KEY,
    creator_id      BIGINT,
    template_name   VARCHAR(200) NOT NULL,
    category        VARCHAR(50) NOT NULL,  -- CODE_HELP / REPORT_GEN / QUIZ / CREATIVE / GENERAL
    system_prompt   TEXT NOT NULL,
    user_prompt_template TEXT,  -- 含 {{variable}} 占位符
    variables       JSONB DEFAULT '[]',  -- [{"name":"topic","type":"text","default":""}]
    model_restriction JSONB,  -- 推荐模型/不适配模型列表
    tags            JSONB DEFAULT '[]',
    use_count       INT DEFAULT 0,
    avg_rating      DECIMAL(3,2),
    visibility      VARCHAR(20) DEFAULT 'PRIVATE',  -- PRIVATE / SHARED / PUBLIC
    status          SMALLINT DEFAULT 1,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_pt_category ON prompt_templates(category);
CREATE INDEX idx_pt_creator ON prompt_templates(creator_id);

-- Prompt使用记录（用于效果评估和改进建议）
CREATE TABLE IF NOT EXISTS prompt_executions (
    id              BIGSERIAL PRIMARY KEY,
    template_id     BIGINT REFERENCES prompt_templates(id),
    user_id         BIGINT,
    model_id        BIGINT REFERENCES model_instances(id),
    rendered_prompt TEXT NOT NULL,
    response_text   TEXT,
    token_count     INT,
    latency_ms      INT,
    user_rating     SMALLINT,  -- 1~5星
    experiment_instance_id BIGINT,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_pe_template ON prompt_executions(template_id);

-- ============================================================
-- RAG知识库
-- ============================================================

-- 知识库定义
CREATE TABLE IF NOT EXISTS knowledge_bases (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(200) NOT NULL,
    description     TEXT,
    kb_type         VARCHAR(30) NOT NULL,  -- COURSE / PLATFORM / TEACHER / PUBLIC
    owner_id        BIGINT,  -- 创建者（教师/管理员）
    course_id       BIGINT,  -- 关联课程
    embedding_model VARCHAR(100) DEFAULT 'bge-large-zh',
    chunk_size      INT DEFAULT 512,
    chunk_overlap   INT DEFAULT 50,
    top_k           INT DEFAULT 5,
    document_count  INT DEFAULT 0,
    total_chars     BIGINT DEFAULT 0,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_kb_type ON knowledge_bases(kb_type);
CREATE INDEX idx_kb_course ON knowledge_bases(course_id);

-- 知识库文档
CREATE TABLE IF NOT EXISTS kb_documents (
    id              BIGSERIAL PRIMARY KEY,
    kb_id           BIGINT NOT NULL REFERENCES knowledge_bases(id) ON DELETE CASCADE,
    file_name       VARCHAR(300) NOT NULL,
    file_type       VARCHAR(20),  -- PDF / DOCX / TXT / MD / HTML
    file_url        VARCHAR(1000),
    file_size       BIGINT DEFAULT 0,
    char_count      INT DEFAULT 0,
    chunk_count     INT DEFAULT 0,
    status          VARCHAR(20) DEFAULT 'PROCESSING',  -- UPLOADING / PROCESSING / READY / ERROR
    error_message   TEXT,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_kbd_kb ON kb_documents(kb_id);

-- ============================================================
-- 智能体（Agent）
-- ============================================================

-- 智能体定义（中度实训——不涉及微调）
CREATE TABLE IF NOT EXISTS agents (
    id              BIGSERIAL PRIMARY KEY,
    creator_id      BIGINT,
    name            VARCHAR(200) NOT NULL,
    description     TEXT,
    role_prompt     TEXT NOT NULL,  -- 角色设定Prompt
    model_id        BIGINT REFERENCES model_instances(id),
    temperature     DECIMAL(3,2) DEFAULT 0.7,
    max_iterations  INT DEFAULT 5,  -- ReAct最大推理轮次
    kb_ids          JSONB DEFAULT '[]',  -- 关联知识库ID列表
    status          VARCHAR(20) DEFAULT 'DRAFT',  -- DRAFT / ACTIVE / ARCHIVED
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_agents_creator ON agents(creator_id);

-- 智能体工具
CREATE TABLE IF NOT EXISTS agent_tools (
    id              BIGSERIAL PRIMARY KEY,
    agent_id        BIGINT NOT NULL REFERENCES agents(id) ON DELETE CASCADE,
    tool_name       VARCHAR(100) NOT NULL,
    tool_type       VARCHAR(30) NOT NULL,  -- BUILTIN / API / PYTHON_FUNC
    description     TEXT,
    tool_config     JSONB NOT NULL,  -- 工具配置
        -- BUILTIN: {"name":"web_search","params":{}}
        -- API: {"url":"...","method":"GET","headers":{}}
        -- PYTHON_FUNC: {"code":"...","timeout":30}
    sort_order      INT DEFAULT 0,
    is_active       BOOLEAN DEFAULT TRUE,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Agent执行日志（ReAct推理链记录）
CREATE TABLE IF NOT EXISTS agent_executions (
    id              BIGSERIAL PRIMARY KEY,
    agent_id        BIGINT NOT NULL REFERENCES agents(id),
    session_id      BIGINT REFERENCES chat_sessions(id),
    user_id         BIGINT,
    user_query      TEXT NOT NULL,
    final_answer    TEXT,
    react_steps     JSONB DEFAULT '[]',  -- [{"thought":"...","action":"...","observation":"..."}]
    total_tokens    INT DEFAULT 0,
    total_time_ms   INT DEFAULT 0,
    status          VARCHAR(20) DEFAULT 'RUNNING',  -- RUNNING / SUCCESS / FAILED / TIMEOUT
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_age_agent ON agent_executions(agent_id);
CREATE INDEX idx_age_user ON agent_executions(user_id);

-- ============================================================
-- AIGC工作台
-- ============================================================

-- AIGC生成任务记录
CREATE TABLE IF NOT EXISTS aigc_tasks (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT,
    task_type       VARCHAR(30) NOT NULL,  -- TEXT_GEN / IMAGE_GEN / TEXT_COMPARE / TRANSLATE
    model_id        BIGINT REFERENCES model_instances(id),
    input_prompt    TEXT NOT NULL,
    output_content  TEXT,
    output_urls     JSONB DEFAULT '[]',  -- 生成图片的URL列表
    status          VARCHAR(20) DEFAULT 'PENDING',  -- PENDING / RUNNING / SUCCESS / FAILED
    token_count     INT DEFAULT 0,
    processing_time_ms INT,
    metadata        JSONB DEFAULT '{}',
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_agc_user ON aigc_tasks(user_id);
