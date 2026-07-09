import logging
from contextlib import asynccontextmanager

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

from app.db.database import init_db, close_db
from app.api import code_eval, report, grades, analytics

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger("eval-svc")


@asynccontextmanager
async def lifespan(app: FastAPI):
    """应用生命周期：初始化数据库→启动服务"""
    logger.info("eval-svc 启动中...")

    # 初始化数据库连接池
    try:
        await init_db()
        logger.info("数据库连接池已就绪")
    except Exception as e:
        logger.warning(f"数据库初始化失败（将以无持久化模式运行）: {e}")

    logger.info("eval-svc 已就绪")
    yield

    # 关闭
    logger.info("eval-svc 正在关闭...")
    try:
        await close_db()
    except Exception:
        pass


app = FastAPI(
    title="eval-svc — 评测服务",
    description="代码评测沙箱、AI辅助批改、报告查重、成绩统计、学情分析",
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

app.include_router(code_eval.router, prefix="/api/eval", tags=["代码评测"])
app.include_router(report.router, prefix="/api/eval", tags=["报告评分"])
app.include_router(grades.router, prefix="/api/eval", tags=["成绩统计"])
app.include_router(analytics.router, prefix="/api/eval", tags=["学情分析"])


@app.get("/api/eval/health")
async def health():
    return {"status": "ok", "service": "eval-svc", "version": "0.2.0"}
