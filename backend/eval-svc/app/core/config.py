"""应用配置 — 通过环境变量注入"""

from pydantic_settings import BaseSettings


class Settings(BaseSettings):
    # 应用基础
    app_name: str = "eval-svc"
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

    # ai-svc 调用地址
    ai_svc_url: str = "http://localhost:8083"

    # 代码执行沙箱
    sandbox_timeout_sec: int = 30
    sandbox_max_memory_mb: int = 256

    # 报告查重阈值
    plagiarism_threshold: float = 0.75

    model_config = {"env_prefix": "EVAL_", "case_sensitive": False}


settings = Settings()
