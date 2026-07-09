"""数据库连接 — asyncpg 连接池

提供全局连接池管理，支持 FastAPI lifespan 集成。
"""

import logging
from typing import Optional, Any, AsyncIterator
from contextlib import asynccontextmanager

import asyncpg

from app.core.config import settings

logger = logging.getLogger("eval-svc.db")

# 全局连接池
_pool: Optional[asyncpg.Pool] = None


async def init_db():
    """初始化数据库连接池 — 在 FastAPI lifespan startup 中调用"""
    global _pool
    logger.info(
        f"连接 PostgreSQL: {settings.db_host}:{settings.db_port}/{settings.db_name}"
    )
    _pool = await asyncpg.create_pool(
        host=settings.db_host,
        port=settings.db_port,
        database=settings.db_name,
        user=settings.db_user,
        password=settings.db_password,
        min_size=settings.db_min_conn,
        max_size=settings.db_max_conn,
    )
    # 快速验证连接
    async with _pool.acquire() as conn:
        version = await conn.fetchval("SELECT version()")
        logger.info(f"数据库连接成功: {version[:60]}...")


async def close_db():
    """关闭数据库连接池 — 在 FastAPI lifespan shutdown 中调用"""
    global _pool
    if _pool:
        await _pool.close()
        logger.info("数据库连接池已关闭")


def get_pool() -> asyncpg.Pool:
    """获取全局连接池（供 service 层使用）"""
    global _pool
    if _pool is None:
        raise RuntimeError("数据库未初始化 — 请先调用 init_db()")
    return _pool


@asynccontextmanager
async def get_conn() -> AsyncIterator[asyncpg.Connection]:
    """获取单个数据库连接（上下文管理器）"""
    pool = get_pool()
    async with pool.acquire() as conn:
        yield conn


async def fetch_one(query: str, *args: Any) -> Optional[asyncpg.Record]:
    """执行查询并返回单行"""
    pool = get_pool()
    async with pool.acquire() as conn:
        return await conn.fetchrow(query, *args)


async def fetch_all(query: str, *args: Any) -> list[asyncpg.Record]:
    """执行查询并返回所有行"""
    pool = get_pool()
    async with pool.acquire() as conn:
        return await conn.fetch(query, *args)


async def execute(query: str, *args: Any) -> str:
    """执行写操作并返回状态"""
    pool = get_pool()
    async with pool.acquire() as conn:
        return await conn.execute(query, *args)


async def fetch_val(query: str, *args: Any) -> Any:
    """执行查询并返回单个值"""
    pool = get_pool()
    async with pool.acquire() as conn:
        return await conn.fetchval(query, *args)
