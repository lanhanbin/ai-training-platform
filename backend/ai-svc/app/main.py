import logging
from contextlib import asynccontextmanager

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from app.api import chat, models, agent, assistant, rag, sessions, prompts
from app.api.models import init_models_from_config
from app.db.database import init_db, close_db
from app.services.model_manager import model_manager

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger("ai-svc")


@asynccontextmanager
async def lifespan(app: FastAPI):
    """应用生命周期：初始化数据库→加载模型→注册路由"""
    logger.info("ai-svc 启动中...")

    # 1. 初始化数据库连接池
    try:
        await init_db()
        logger.info("数据库连接池已就绪")
    except Exception as e:
        logger.warning(f"数据库初始化失败（将以无持久化模式运行）: {e}")

    # 2. 初始化模型注册表
    await init_models_from_config()

    logger.info("ai-svc 已就绪")
    yield

    # 关闭
    logger.info("ai-svc 正在关闭...")
    try:
        await close_db()
    except Exception:
        pass


app = FastAPI(
    title="ai-svc — AI 能力服务",
    description="模型推理路由、对话会话管理、AI助教、Prompt模板、RAG知识库、智能体搭建",
    version="0.2.0",
    lifespan=lifespan,
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

# 注册路由
app.include_router(chat.router, prefix="/api/ai", tags=["对话推理"])
app.include_router(models.router, prefix="/api/ai", tags=["模型管理"])
app.include_router(sessions.router, prefix="/api/ai/sessions", tags=["对话会话"])
app.include_router(assistant.router, prefix="/api/ai/assistant", tags=["AI助教"])
app.include_router(prompts.router, prefix="/api/ai/prompts", tags=["Prompt模板"])
app.include_router(rag.router, prefix="/api/ai/rag", tags=["RAG知识库"])
app.include_router(agent.router, prefix="/api/ai/agent", tags=["智能体"])


@app.get("/api/ai/health")
async def health():
    models = model_manager.online_model_names() if model_manager else []
    return {
        "status": "ok",
        "service": "ai-svc",
        "version": "0.2.0",
        "models": models,
    }
