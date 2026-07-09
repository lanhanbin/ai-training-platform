-- ============================================================
-- AI通识实训平台 — 教学服务表 (edu-svc)
-- 课程 / 章节 / 知识点 / 学习记录 / 作业 / 考试 / 通知
-- Flyway: V2__edu_schema.sql
-- ============================================================

-- 课程模板（平台预置/教师自建）
CREATE TABLE IF NOT EXISTS courses (
    id              BIGSERIAL PRIMARY KEY,
    title           VARCHAR(200) NOT NULL,
    description     TEXT,
    cover_url       VARCHAR(500),
    creator_id      BIGINT NOT NULL REFERENCES users(id),
    institution_id  BIGINT REFERENCES institutions(id),
    course_type     VARCHAR(20) DEFAULT 'PUBLIC',  -- PUBLIC=平台预置 / PRIVATE=教师自建 / SHARED=校内共享
    ai_x_direction  VARCHAR(50),  -- AI+X方向：智能制造/医疗健康/通用
    difficulty      VARCHAR(20) DEFAULT 'BEGINNER',  -- BEGINNER / INTERMEDIATE / ADVANCED
    total_hours     INT DEFAULT 0,  -- 总学时
    theory_hours    INT DEFAULT 0,  -- 理论学时
    lab_hours       INT DEFAULT 0,  -- 实训学时
    status          VARCHAR(20) DEFAULT 'DRAFT',  -- DRAFT / PUBLISHED / ARCHIVED
    version         INT DEFAULT 1,
    copy_from_id    BIGINT,  -- 复制来源课程ID
    tags            JSONB DEFAULT '[]',
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_courses_creator ON courses(creator_id);
CREATE INDEX idx_courses_type ON courses(course_type);
CREATE INDEX idx_courses_status ON courses(status);
CREATE INDEX idx_courses_direction ON courses(ai_x_direction);

-- 课程-班级关联（一个课程可以分配给多个班级）
CREATE TABLE IF NOT EXISTS course_classes (
    course_id       BIGINT NOT NULL REFERENCES courses(id) ON DELETE CASCADE,
    class_id        BIGINT NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
    teacher_id      BIGINT REFERENCES users(id),
    start_date      DATE,
    end_date        DATE,
    status          VARCHAR(20) DEFAULT 'ACTIVE',  -- ACTIVE / COMPLETED
    PRIMARY KEY (course_id, class_id)
);

-- 章
CREATE TABLE IF NOT EXISTS chapters (
    id              BIGSERIAL PRIMARY KEY,
    course_id       BIGINT NOT NULL REFERENCES courses(id) ON DELETE CASCADE,
    title           VARCHAR(200) NOT NULL,
    description     TEXT,
    sort_order      INT NOT NULL DEFAULT 0,
    theory_hours    INT DEFAULT 0,
    lab_hours       INT DEFAULT 0,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_chapters_course ON chapters(course_id);

-- 节
CREATE TABLE IF NOT EXISTS sections (
    id              BIGSERIAL PRIMARY KEY,
    chapter_id      BIGINT NOT NULL REFERENCES chapters(id) ON DELETE CASCADE,
    title           VARCHAR(200) NOT NULL,
    description     TEXT,
    section_type    VARCHAR(20) NOT NULL,  -- THEORY=理论 / LAB=实训 / QUIZ=测验
    sort_order      INT NOT NULL DEFAULT 0,
    estimated_minutes INT DEFAULT 45,  -- 预计学时（分钟）
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_sections_chapter ON sections(chapter_id);

-- 知识点
CREATE TABLE IF NOT EXISTS knowledge_points (
    id              BIGSERIAL PRIMARY KEY,
    section_id      BIGINT NOT NULL REFERENCES sections(id) ON DELETE CASCADE,
    title           VARCHAR(200) NOT NULL,
    content_type    VARCHAR(20) NOT NULL,  -- VIDEO / DOCUMENT / INTERACTIVE / MARKDOWN
    content_url     VARCHAR(1000),
    content_text    TEXT,  -- 直接嵌入的内容（Markdown/HTML）
    duration_seconds INT,  -- 视频时长（秒）
    sort_order      INT DEFAULT 0,
    required        BOOLEAN DEFAULT TRUE,  -- 是否必修
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_kp_section ON knowledge_points(section_id);

-- 章节-实验关联（一个节可以绑定零个或多个实验）
CREATE TABLE IF NOT EXISTS section_experiments (
    id              BIGSERIAL PRIMARY KEY,
    section_id      BIGINT NOT NULL REFERENCES sections(id) ON DELETE CASCADE,
    experiment_id   BIGINT NOT NULL,  -- 引用 lab-svc 的实验 ID（跨服务外键，应用层保证）
    is_required     BOOLEAN DEFAULT TRUE,
    sort_order      INT DEFAULT 0,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_se_section ON section_experiments(section_id);

-- 教学资源库
CREATE TABLE IF NOT EXISTS teaching_resources (
    id              BIGSERIAL PRIMARY KEY,
    uploader_id     BIGINT NOT NULL REFERENCES users(id),
    institution_id  BIGINT REFERENCES institutions(id),
    resource_type   VARCHAR(20) NOT NULL,  -- VIDEO / DOCUMENT / IMAGE / DATASET / OTHER
    file_name       VARCHAR(300) NOT NULL,
    file_size       BIGINT DEFAULT 0,
    file_url        VARCHAR(1000) NOT NULL,
    mime_type       VARCHAR(100),
    tags            JSONB DEFAULT '[]',
    description     TEXT,
    visibility      VARCHAR(20) DEFAULT 'PRIVATE',  -- PRIVATE / SHARED / PUBLIC
    download_count  INT DEFAULT 0,
    status          SMALLINT DEFAULT 1,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_tr_uploader ON teaching_resources(uploader_id);
CREATE INDEX idx_tr_type ON teaching_resources(resource_type);

-- 课程快照（版本管理，每次发布时创建快照）
CREATE TABLE IF NOT EXISTS course_snapshots (
    id              BIGSERIAL PRIMARY KEY,
    course_id       BIGINT NOT NULL REFERENCES courses(id) ON DELETE CASCADE,
    version         INT NOT NULL,
    snapshot_data   JSONB NOT NULL,  -- 完整课程结构 JSON
    change_log      TEXT,
    created_by      BIGINT REFERENCES users(id),
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_cs_course ON course_snapshots(course_id);

-- ============================================================
-- 学习记录
-- ============================================================

-- 学生学习进度（按课程）
CREATE TABLE IF NOT EXISTS learning_progress (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL REFERENCES users(id),
    course_id       BIGINT NOT NULL REFERENCES courses(id),
    class_id        BIGINT REFERENCES classes(id),
    total_sections  INT DEFAULT 0,
    completed_sections INT DEFAULT 0,
    total_labs      INT DEFAULT 0,
    completed_labs  INT DEFAULT 0,
    progress_pct    DECIMAL(5,2) DEFAULT 0,  -- 百分比 0.00~100.00
    total_score     DECIMAL(8,2),  -- 课程总成绩
    started_at      TIMESTAMP,
    completed_at    TIMESTAMP,
    last_access_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(user_id, course_id, class_id)
);
CREATE INDEX idx_lp_user ON learning_progress(user_id);
CREATE INDEX idx_lp_course ON learning_progress(course_id);
CREATE INDEX idx_lp_class ON learning_progress(class_id);

-- 知识节点学习记录（精细到知识点级别）
CREATE TABLE IF NOT EXISTS kp_learning_records (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL REFERENCES users(id),
    kp_id           BIGINT NOT NULL REFERENCES knowledge_points(id),
    view_count      INT DEFAULT 0,
    total_duration   INT DEFAULT 0,  -- 总观看/学习时长（秒）
    is_completed    BOOLEAN DEFAULT FALSE,
    first_view_at   TIMESTAMP,
    last_view_at    TIMESTAMP,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(user_id, kp_id)
);
CREATE INDEX idx_klr_user ON kp_learning_records(user_id);

-- 节学习记录
CREATE TABLE IF NOT EXISTS section_learning_records (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL REFERENCES users(id),
    section_id      BIGINT NOT NULL REFERENCES sections(id),
    course_id       BIGINT NOT NULL REFERENCES courses(id),
    status          VARCHAR(20) DEFAULT 'NOT_STARTED',  -- NOT_STARTED / IN_PROGRESS / COMPLETED
    time_spent      INT DEFAULT 0,  -- 学习时长（秒）
    started_at      TIMESTAMP,
    completed_at    TIMESTAMP,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(user_id, section_id)
);
CREATE INDEX idx_slr_user ON section_learning_records(user_id);
CREATE INDEX idx_slr_section ON section_learning_records(section_id);

-- ============================================================
-- 作业系统
-- ============================================================

-- 作业定义
CREATE TABLE IF NOT EXISTS assignments (
    id              BIGSERIAL PRIMARY KEY,
    course_id       BIGINT NOT NULL REFERENCES courses(id),
    class_id        BIGINT REFERENCES classes(id),
    creator_id      BIGINT NOT NULL REFERENCES users(id),
    title           VARCHAR(200) NOT NULL,
    description     TEXT,
    assignment_type VARCHAR(20) NOT NULL,  -- HOMEWORK / LAB_REPORT / PROJECT
    total_score     DECIMAL(5,1) NOT NULL DEFAULT 100,
    allow_late      BOOLEAN DEFAULT FALSE,
    late_penalty    DECIMAL(5,1) DEFAULT 0,  -- 迟交扣分
    start_time      TIMESTAMP,
    due_time        TIMESTAMP NOT NULL,
    status          VARCHAR(20) DEFAULT 'PUBLISHED',  -- DRAFT / PUBLISHED / CLOSED
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_assign_course ON assignments(course_id);
CREATE INDEX idx_assign_class ON assignments(class_id);

-- 作业提交
CREATE TABLE IF NOT EXISTS assignment_submissions (
    id              BIGSERIAL PRIMARY KEY,
    assignment_id   BIGINT NOT NULL REFERENCES assignments(id),
    user_id         BIGINT NOT NULL REFERENCES users(id),
    content         TEXT,  -- 文本提交内容
    attachment_urls JSONB DEFAULT '[]',  -- 附件URL列表
    status          VARCHAR(20) DEFAULT 'DRAFT',  -- DRAFT / SUBMITTED / GRADED / RETURNED
    score           DECIMAL(5,1),
    ai_score        DECIMAL(5,1),  -- AI预评分
    teacher_comment TEXT,
    ai_comment      TEXT,  -- AI评语
    submitted_at    TIMESTAMP,
    graded_at       TIMESTAMP,
    graded_by       BIGINT REFERENCES users(id),
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(assignment_id, user_id)
);
CREATE INDEX idx_as_assign ON assignment_submissions(assignment_id);
CREATE INDEX idx_as_user ON assignment_submissions(user_id);

-- ============================================================
-- 考试系统
-- ============================================================

-- 题库
CREATE TABLE IF NOT EXISTS question_bank (
    id              BIGSERIAL PRIMARY KEY,
    creator_id      BIGINT NOT NULL REFERENCES users(id),
    question_type   VARCHAR(20) NOT NULL,  -- SINGLE_CHOICE / MULTI_CHOICE / TRUE_FALSE / SHORT_ANSWER / ESSAY / CODE
    difficulty      VARCHAR(20) DEFAULT 'MEDIUM',  -- EASY / MEDIUM / HARD
    content         TEXT NOT NULL,  -- 题目内容（Markdown）
    options         JSONB,  -- 选项 [{key,text}]
    answer          TEXT,  -- 正确答案
    answer_explain  TEXT,  -- 答案解析
    tags            JSONB DEFAULT '[]',
    score           DECIMAL(5,1) DEFAULT 5,
    knowledge_point_id BIGINT REFERENCES knowledge_points(id),
    status          SMALLINT DEFAULT 1,
    usage_count     INT DEFAULT 0,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_qb_type ON question_bank(question_type);
CREATE INDEX idx_qb_difficulty ON question_bank(difficulty);
CREATE INDEX idx_qb_creator ON question_bank(creator_id);

-- 试卷/考试定义
CREATE TABLE IF NOT EXISTS exams (
    id              BIGSERIAL PRIMARY KEY,
    course_id       BIGINT NOT NULL REFERENCES courses(id),
    class_id        BIGINT REFERENCES classes(id),
    creator_id      BIGINT NOT NULL REFERENCES users(id),
    title           VARCHAR(200) NOT NULL,
    description     TEXT,
    total_score     DECIMAL(6,1) NOT NULL DEFAULT 100,
    duration_minutes INT NOT NULL DEFAULT 90,
    start_time      TIMESTAMP NOT NULL,
    end_time        TIMESTAMP NOT NULL,
    exam_type       VARCHAR(20) DEFAULT 'FINAL',  -- MIDTERM / FINAL / QUIZ / PRACTICE
    shuffle_questions BOOLEAN DEFAULT FALSE,  -- 题目乱序
    shuffle_options  BOOLEAN DEFAULT TRUE,   -- 选项乱序
    show_answer_after BOOLEAN DEFAULT FALSE, -- 考后是否显示答案
    allow_retake    BOOLEAN DEFAULT FALSE,
    max_retakes     INT DEFAULT 0,
    status          VARCHAR(20) DEFAULT 'DRAFT',
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_exams_course ON exams(course_id);
CREATE INDEX idx_exams_class ON exams(class_id);

-- 试卷-题目关联
CREATE TABLE IF NOT EXISTS exam_questions (
    id              BIGSERIAL PRIMARY KEY,
    exam_id         BIGINT NOT NULL REFERENCES exams(id) ON DELETE CASCADE,
    question_id     BIGINT NOT NULL REFERENCES question_bank(id),
    score           DECIMAL(5,1) NOT NULL,
    sort_order      INT DEFAULT 0
);
CREATE INDEX idx_eq_exam ON exam_questions(exam_id);

-- 学生考试记录
CREATE TABLE IF NOT EXISTS exam_records (
    id              BIGSERIAL PRIMARY KEY,
    exam_id         BIGINT NOT NULL REFERENCES exams(id),
    user_id         BIGINT NOT NULL REFERENCES users(id),
    status          VARCHAR(20) DEFAULT 'NOT_STARTED',  -- NOT_STARTED / IN_PROGRESS / SUBMITTED / GRADED
    total_score     DECIMAL(6,1),
    started_at      TIMESTAMP,
    submitted_at    TIMESTAMP,
    graded_at       TIMESTAMP,
    graded_by       BIGINT REFERENCES users(id),
    attempt         INT DEFAULT 1,
    ip_address      VARCHAR(50),
    UNIQUE(exam_id, user_id, attempt)
);
CREATE INDEX idx_er_exam ON exam_records(exam_id);
CREATE INDEX idx_er_user ON exam_records(user_id);

-- 学生答题明细
CREATE TABLE IF NOT EXISTS exam_answers (
    id              BIGSERIAL PRIMARY KEY,
    record_id       BIGINT NOT NULL REFERENCES exam_records(id) ON DELETE CASCADE,
    question_id     BIGINT NOT NULL REFERENCES question_bank(id),
    student_answer  TEXT,
    is_correct      BOOLEAN,
    score           DECIMAL(5,1),
    ai_graded       BOOLEAN DEFAULT FALSE,  -- 主观题是否AI打分
    ai_feedback     TEXT,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_ea_record ON exam_answers(record_id);

-- ============================================================
-- 通知消息
-- ============================================================

CREATE TABLE IF NOT EXISTS notifications (
    id              BIGSERIAL PRIMARY KEY,
    sender_id       BIGINT REFERENCES users(id),  -- NULL=系统消息
    title           VARCHAR(200) NOT NULL,
    content         TEXT,
    notify_type     VARCHAR(30) NOT NULL,  -- SYSTEM / COURSE / ASSIGNMENT / EXAM / CLASS
    target_type     VARCHAR(20) DEFAULT 'ALL',  -- ALL / ROLE / CLASS / USER
    target_ids      JSONB,  -- 目标ID列表
    link_url        VARCHAR(500),
    status          SMALLINT DEFAULT 1,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 用户通知阅读状态
CREATE TABLE IF NOT EXISTS notification_reads (
    notification_id BIGINT NOT NULL REFERENCES notifications(id) ON DELETE CASCADE,
    user_id         BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    is_read         BOOLEAN DEFAULT FALSE,
    read_at         TIMESTAMP,
    PRIMARY KEY (notification_id, user_id)
);
