# Redis 缓存键设计

> 本文档定义 AI 通识实训平台中 Redis 缓存键的命名规范、数据结构、过期策略。

---

## 命名规范

```
{服务域}:{资源类型}:{标识符}:{子资源}
```

- 全小写，冒号分隔
- 使用 `_` 连接多词标识符
- TTL 优先使用常量定义

## 键空间规划

### 1. 认证域 (auth)

| 键模板 | 类型 | TTL | 说明 |
|--------|------|-----|------|
| `auth:refresh_token:{token_hash}` | STRING | 7天 | 刷新令牌 → user_id JSON |
| `auth:access_token:{token_hash}` | STRING | 30min | JWT黑名单（登出后加入） |
| `auth:login_attempts:{username}` | STRING | 30min | 登录失败计数 |
| `auth:user_sessions:{user_id}` | SET | — | 用户的活跃session_id集合 |
| `auth:session:{session_id}` | HASH | 2h | 会话详情(user_id/ip/device/created_at) |

### 2. 用户域 (user)

| 键模板 | 类型 | TTL | 说明 |
|--------|------|-----|------|
| `user:info:{user_id}` | HASH | 1h | 用户基本信息缓存 |
| `user:permissions:{user_id}` | SET | 30min | 权限码集合 |
| `user:roles:{user_id}` | SET | 30min | 角色码集合 |
| `user:online:{user_id}` | STRING | 5min | 心跳标记（用于在线状态判断） |

### 3. 课程域 (course)

| 键模板 | 类型 | TTL | 说明 |
|--------|------|-----|------|
| `course:struct:{course_id}` | STRING(JSON) | 10min | 课程完整结构（章→节→知识点的嵌套JSON） |
| `course:chapters:{course_id}` | LIST | 10min | 章节ID列表(ordered) |
| `course:kp_tree:{course_id}` | STRING(JSON) | 10min | 知识点树 |

### 4. 实训域 (lab)

| 键模板 | 类型 | TTL | 说明 |
|--------|------|-----|------|
| `lab:instance:{instance_id}` | HASH | 实验期间 | 实验实例运行时状态 |
| `lab:instance:actions:{instance_id}` | LIST | 24h | 最近100条操作日志 |
| `lab:container:{container_id}` | HASH | 容器期间 | 容器状态(IP/port/status/started_at) |
| `lab:quotas:user:{user_id}` | HASH | — | 用户资源配额(已用/上限) |
| `lab:gpu:available:{vendor}` | SET | 实时 | 可用的GPU节点ID |

### 5. AI域 (ai)

| 键模板 | 类型 | TTL | 说明 |
|--------|------|-----|------|
| `ai:chat:session:{session_id}` | LIST | 24h | 最近50条消息ID |
| `ai:chat:context:{session_id}` | STRING(JSON) | 24h | 压缩后的对话上下文 |
| `ai:model:status:{model_id}` | STRING | 10s | 模型健康状态(ONLINE/OFFLINE/LOADING) |
| `ai:model:queue:{model_id}` | LIST | — | 推理请求队列 |
| `ai:model:rate_limit:{model_id}` | STRING | 1s | 模型速率限制计数 |
| `ai:model:routing` | STRING(JSON) | 30s | 路由策略表快照 |
| `ai:rag:cache:{kb_id}:{query_hash}` | STRING(JSON) | 30min | RAG检索结果缓存 |
| `ai:stream:{session_id}` | PUB/SUB | — | SSE流式输出的Pub/Sub频道 |

### 6. 评测域 (eval)

| 键模板 | 类型 | TTL | 说明 |
|--------|------|-----|------|
| `eval:code:job:{job_id}` | HASH | 10min | 代码评测任务状态 |
| `eval:code:result:{submission_id}` | STRING(JSON) | 1h | 评测结果缓存 |
| `eval:grade:lock:{user_id}:{course_id}` | STRING | 10s | 成绩计算分布式锁 |

### 7. 管理域 (admin)

| 键模板 | 类型 | TTL | 说明 |
|--------|------|-----|------|
| `admin:gpu:metrics:{node_id}` | STRING(JSON) | 10s | GPU实时指标 |
| `admin:gpu:metrics_history:{node_id}` | TS (TimeSeries) | 24h | GPU时序数据(若不用Prometheus) |
| `admin:rate_limit:{ip}` | STRING | 1min | API限流计数 |
| `admin:lock:deploy` | STRING | 300s | 部署全局锁 |

### 8. 通知域 (notify)

| 键模板 | 类型 | TTL | 说明 |
|--------|------|-----|------|
| `notify:unread:{user_id}` | SET | — | 未读通知ID集合 |
| `notify:ws:channel:user:{user_id}` | PUB/SUB | — | WebSocket用户专属频道 |
| `notify:ws:channel:class:{class_id}` | PUB/SUB | — | WebSocket班级频道 |

---

## 缓存更新策略

| 策略 | 适用场景 | 实现 |
|------|---------|------|
| **Cache-Aside** | 用户信息、课程结构 | 读时检查→未命中则查DB→写入Redis+设TTL |
| **Write-Through** | 实验实例状态 | 写DB的同时更新Redis |
| **Write-Behind** | GPU指标 | 先写Redis→异步批量写DB(5s间隔) |
| **TTL自动过期** | JWT Token、会话 | 写入时设置TTL，过期自动删除 |

## 缓存失效

- **课程结构变更** → 删除 `course:struct:*` 和 `course:chapters:*`
- **用户权限变更** → 删除 `user:permissions:*` 和 `user:roles:*`
- **模型上下线** → 删除 `ai:model:routing` 和更新 `ai:model:status:*`
- **学期结束归档** → 批量删除该学期的所有课程缓存
