# AI 通识实训平台

面向职业院校的人工智能通识教育实训平台，支持零代码/低代码交互式实验、多模型并行推理、GPU多厂商自适应、私有化本地部署。

## 项目结构

```
ai-training-platform/
├── frontend/                # Vue 3 + TypeScript 前端工程
│   └── src/
│       ├── views/           # 页面组件（学生/教师/管理员三端）
│       ├── components/      # 公共组件（实验组件库）
│       ├── composables/     # 组合式函数
│       ├── stores/          # Pinia 状态管理
│       ├── api/             # API 客户端
│       ├── router/          # 路由配置
│       └── types/           # TypeScript 类型定义
├── backend/
│   ├── gateway/             # Spring Cloud Gateway 网关
│   ├── edu-svc/             # 教学服务（Java/Spring Boot 3）
│   ├── lab-svc/             # 实训服务（Java/Spring Boot 3）
│   ├── ai-svc/              # AI 能力服务（Python/FastAPI）
│   ├── eval-svc/            # 评测服务（Python/FastAPI）
│   └── admin-svc/           # 管理服务（Java/Spring Boot 3）
├── infra/
│   ├── docker-compose/      # Docker Compose 本地开发环境
│   ├── gpu-adapter/         # GPU 多厂商适配层
│   ├── k8s/                 # Kubernetes 部署清单
│   └── offline-package/     # 离线部署打包脚本
└── docs/                    # 项目文档
```

## 快速开始

### 环境要求

- Node.js >= 18
- Java 17+
- Python >= 3.11
- Docker & Docker Compose
- (可选) GPU + CUDA/CANN/SUPA/Neuware 驱动

### 本地开发

```bash
# 1. 启动基础设施
cd infra/docker-compose
docker compose -f dev.yml up -d

# 2. 启动后端服务
# Java 服务
cd backend/gateway && ./mvnw spring-boot:run
cd backend/edu-svc && ./mvnw spring-boot:run
cd backend/lab-svc && ./mvnw spring-boot:run
cd backend/admin-svc && ./mvnw spring-boot:run

# Python 服务
cd backend/ai-svc && pip install -r requirements.txt && python -m app.main
cd backend/eval-svc && pip install -r requirements.txt && python -m app.main

# 3. 启动前端
cd frontend && npm install && npm run dev
```

### 技术栈

| 层次 | 技术 |
|------|------|
| 前端 | Vue 3 + TypeScript + Vite 5 + Element Plus |
| BFF网关 | Spring Cloud Gateway |
| 教学服务 | Spring Boot 3 + Spring Data JPA |
| AI服务 | Python FastAPI + vLLM + LangChain |
| 数据库 | PostgreSQL 15 |
| 缓存 | Redis 7 |
| 对象存储 | MinIO |
| 消息队列 | RabbitMQ |
| 搜索引擎 | Elasticsearch 8 |
| 服务注册 | Nacos 2.x |
| 监控 | Prometheus + Grafana |

## 许可证

内部项目
