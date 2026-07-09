# 数据库 Schema 设计总结

> 版本: 1.0 | 日期: 2026-07-09 | 对应开发实施计划 T02

---

## 一、总览

| 维度 | 数据 |
|------|------|
| **迁移脚本数** | 7 个（V1~V7） |
| **总表数** | 52 张 |
| **索引数** | 80+ |
| **种子数据条数** | 角色5、权限29、配置18、镜像映射8、容器模板6、Prompt模板3 |

## 二、表按服务域分组

### 2.1 共享基础表（V1_shared）— 7 表

| 表名 | 说明 | 关键字段 |
|------|------|---------|
| `institutions` | 学校/机构 | name, code, status |
| `departments` | 院系 | parent_id(树形), institution_id |
| `majors` | 专业 | department_id, ai_x_direction |
| `semesters` | 学期 | start_date, end_date, is_current |
| `users` | 用户 | role, student_no, department_id, major_id |
| `roles` | 角色定义 | code(STUDENT/TEACHER/ADMIN/...), is_system |
| `permissions` | 权限定义 | code(course:view/lab:start/...), module |
| `role_permissions` | 角色-权限关联 | (role_id, permission_id) |
| `user_roles` | 用户-角色关联 | (user_id, role_id) |
| `refresh_tokens` | JWT刷新令牌 | token, expires_at, revoked |
| `login_logs` | 登录日志 | login_status, ip_address |
| `classes` | 班级 | invite_code, ai_x_direction, default_model |
| `class_students` | 班级-学生 | (class_id, student_id) |
| `system_configs` | 系统配置 | config_key, config_value |

### 2.2 教学服务（V2_edu）— 18 表

| 表名 | 说明 |
|------|------|
| `courses` | 课程（模板/自建/共享） |
| `course_classes` | 课程-班级关联 |
| `chapters` | 章 |
| `sections` | 节（理论/实训/测验） |
| `knowledge_points` | 知识点 |
| `section_experiments` | 节-实验关联 |
| `teaching_resources` | 教学资源库 |
| `course_snapshots` | 课程版本快照 |
| `learning_progress` | 学习进度（课程级） |
| `kp_learning_records` | 知识点学习记录 |
| `section_learning_records` | 节学习记录 |
| `assignments` | 作业定义 |
| `assignment_submissions` | 作业提交 |
| `question_bank` | 题库 |
| `exams` | 考试定义 |
| `exam_questions` | 试卷-题目关联 |
| `exam_records` | 考试记录 |
| `exam_answers` | 答题明细 |
| `notifications` | 通知消息 |
| `notification_reads` | 通知已读状态 |

### 2.3 实训服务（V3_lab）— 8 表

| 表名 | 说明 |
|------|------|
| `experiments` | 实验模板定义 |
| `experiment_params` | 实验可调参数 |
| `eval_rules` | 评测规则 |
| `report_templates` | 实验报告模板 |
| `experiment_instances` | 实验运行时实例 |
| `experiment_actions` | 实验操作日志 |
| `datasets` | 数据集 |
| `dataset_versions` | 数据集版本 |
| `experiment_reports` | 实验报告提交 |
| `container_templates` | 容器模板 |
| `gpu_image_mappings` | GPU厂商-Docker镜像映射 |

### 2.4 AI能力服务（V4_ai）— 10 表

| 表名 | 说明 |
|------|------|
| `model_providers` | 模型厂商 |
| `model_instances` | 模型实例（已部署） |
| `model_routing_rules` | 模型路由策略 |
| `chat_sessions` | 对话会话 |
| `chat_messages` | 对话消息 |
| `prompt_templates` | Prompt模板库 |
| `prompt_executions` | Prompt使用记录 |
| `knowledge_bases` | RAG知识库 |
| `kb_documents` | 知识库文档 |
| `agents` | 智能体定义 |
| `agent_tools` | 智能体工具 |
| `agent_executions` | Agent执行日志 |
| `aigc_tasks` | AIGC任务记录 |

### 2.5 评测服务（V5_eval）— 6 表

| 表名 | 说明 |
|------|------|
| `code_evaluations` | 代码评测记录 |
| `ai_grading_records` | AI辅助批改 |
| `report_similarity` | 报告查重 |
| `grade_records` | 成绩记录 |
| `course_final_grades` | 课程总评 |
| `knowledge_mastery` | 知识点掌握度 |
| `learning_behaviors` | 学习行为分析 |
| `learning_alerts` | 学困生预警 |

### 2.6 管理服务（V6_admin）— 7 表

| 表名 | 说明 |
|------|------|
| `gpu_nodes` | GPU服务器节点 |
| `gpu_metrics` | GPU监控指标 |
| `gpu_failures` | GPU故障记录 |
| `audit_logs` | 操作审计日志 |
| `security_alerts` | 安全告警 |
| `semester_archives` | 学期归档 |
| `archive_policies` | 归档策略 |
| `backup_records` | 备份记录 |
| `system_upgrades` | 系统升级记录 |

---

## 三、跨服务关系

以下为跨服务逻辑外键（应用层保证一致性）：

| 源表.字段 | 目标服务 | 目标表 | 用途 |
|-----------|---------|--------|------|
| `section_experiments.experiment_id` | lab-svc | `experiments.id` | 节绑定实验 |
| `experiment_instances.user_id` | edu-svc | `users.id` | 实验关联学生 |
| `experiment_instances.course_id` | edu-svc | `courses.id` | 实验关联课程 |
| `experiment_instances.class_id` | edu-svc | `classes.id` | 实验关联班级 |
| `chat_sessions.user_id` | edu-svc | `users.id` | 对话关联用户 |
| `chat_sessions.experiment_instance_id` | lab-svc | `experiment_instances.id` | 对话关联实验 |
| `agents.kb_ids` | ai-svc | `knowledge_bases.id` | 智能体关联知识库 |
| `grade_records.source_id` | edu/lab-svc | (动态) | 成绩关联来源 |
| `audit_logs.user_id` | edu-svc | `users.id` | 审计日志关联用户 |

---

## 四、Redis 缓存键（8个域，40+键模板）

详见 `docs/Redis缓存键设计.md`，核心域：auth / user / course / lab / ai / eval / admin / notify

## 五、MinIO 对象存储（11个桶）

详见 `docs/MinIO存储规划.md`，包括 teaching-resources / datasets / experiment-screenshots 等

## 六、种子数据已预置

- ✅ 5 种角色（含完整权限矩阵）
- ✅ 29 条权限定义（7 模块）
- ✅ 18 项系统配置
- ✅ 8 条 GPU镜像映射
- ✅ 6 个容器模板
- ✅ 3 个 AI 助教 Prompt 模板
- ⏳ 模型实例（运行时通过管理端部署后创建）

---

## 七、下一步

1. 执行 `docker compose -f infra/docker-compose/dev.yml up -d` 验证所有表创建
2. 启动后端微服务验证 DB 连接正常
3. 进入 **T03 认证与 RBAC** 开发（基于 users/roles/permissions 表实现 JWT 鉴权）
