"""应用配置 — 通过环境变量注入"""

from pydantic_settings import BaseSettings
from typing import Optional


class Settings(BaseSettings):
    # 应用基础
    app_name: str = "ai-svc"
    app_version: str = "0.1.0"
    debug: bool = False
    log_level: str = "INFO"

    # 数据库
    db_host: str = "localhost"
    db_port: int = 5432
    db_name: str = "ai_training"
    db_user: str = "postgres"
    db_password: str = "postgres"
    db_min_conn: int = 2
    db_max_conn: int = 20

    # Redis
    redis_url: str = "redis://localhost:6379/0"

    # vLLM
    vllm_endpoints: str = "http://localhost:8000"

    # Milvus
    milvus_host: str = "localhost"
    milvus_port: int = 19530

    # JWT — 与 Gateway 保持一致
    jwt_secret: str = "change-me-in-production"

    # AI 配置
    default_max_tokens: int = 4096
    default_temperature: float = 0.7

    model_config = {"env_prefix": "AI_", "case_sensitive": False}


settings = Settings()
