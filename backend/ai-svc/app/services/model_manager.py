"""
模型管理器 — 管理已部署的 AI 模型实例

负责:
  1. 从 PostgreSQL 读取 model_instances 表
  2. 缓存热门模型配置
  3. 按任务类型路由请求
  4. 定期健康检查并更新模型状态
"""

import logging
from dataclasses import dataclass
from typing import Dict, List, Optional
from datetime import datetime, timedelta

logger = logging.getLogger("ai-svc.model-manager")


@dataclass
class ModelInstance:
    """模型实例"""
    id: int
    model_name: str
    display_name: str
    endpoint_url: str
    model_size: str = ""
    gpu_required: bool = True
    gpu_memory_gb: float = 0.0
    max_tokens: int = 4096
    temperature: float = 0.7
    status: str = "OFFLINE"     # ONLINE / OFFLINE / LOADING / ERROR
    supported_tasks: List[str] = None
    provider_name: str = ""

    def __post_init__(self):
        if self.supported_tasks is None:
            self.supported_tasks = ["chat"]


class ModelManager:
    """
    模型管理器

    当前版本使用内存缓存（由数据库驱动刷新），
    后续可扩展 Redis 缓存 + PostgreSQL 触发器同步。
    """

    def __init__(self):
        self._models: Dict[str, ModelInstance] = {}       # model_name -> ModelInstance
        self._by_task: Dict[str, List[ModelInstance]] = {}  # task_type -> [ModelInstance]
        self._last_sync: Optional[datetime] = None

    # ==================== 模型注册 ====================

    def load_from_list(self, models: List[dict]):
        """从数据库查询结果加载模型列表（当前为字典列表方式）"""
        self._models.clear()
        self._by_task.clear()

        for row in models:
            mi = ModelInstance(
                id=row.get("id", 0),
                model_name=row.get("model_name", ""),
                display_name=row.get("display_name", row.get("model_name", "")),
                endpoint_url=row.get("endpoint_url", ""),
                model_size=row.get("model_size", ""),
                gpu_required=row.get("gpu_required", True),
                gpu_memory_gb=float(row.get("gpu_memory_gb", 0)),
                max_tokens=row.get("max_tokens", 4096),
                temperature=float(row.get("temperature", 0.7)),
                status=row.get("status", "OFFLINE"),
                supported_tasks=row.get("supported_tasks", ["chat"]),
                provider_name=row.get("provider_name", ""),
            )
            self._models[mi.model_name] = mi

            # 按任务类型索引
            for task in mi.supported_tasks:
                if task not in self._by_task:
                    self._by_task[task] = []
                self._by_task[task].append(mi)

        self._last_sync = datetime.now()
        logger.info(f"模型管理器已加载 {len(self._models)} 个模型实例")

    # ==================== 查询 ====================

    def get_model(self, model_name: str) -> Optional[ModelInstance]:
        return self._models.get(model_name)

    def list_models(self, status: str = None) -> List[ModelInstance]:
        models = list(self._models.values())
        if status:
            models = [m for m in models if m.status == status]
        return models

    def list_online_models(self) -> List[ModelInstance]:
        return [m for m in self._models.values() if m.status == "ONLINE"]

    def get_models_for_task(self, task_type: str) -> List[ModelInstance]:
        return self._by_task.get(task_type, [])

    def model_names(self) -> List[str]:
        return list(self._models.keys())

    def online_model_names(self) -> List[str]:
        return [m.model_name for m in self._models.values() if m.status == "ONLINE"]

    # ==================== 模型状态更新 ====================

    def update_status(self, model_name: str, status: str):
        if model_name in self._models:
            self._models[model_name].status = status

    def get_endpoint_url(self, model_name: str) -> Optional[str]:
        model = self._models.get(model_name)
        return model.endpoint_url if model else None

    # ==================== 负载均衡 ====================
    # 简单轮询（后续可扩展为基于 GPU 利用率的智能路由）

    _round_robin_index: int = 0

    def select_endpoint(self, candidates: List[ModelInstance]) -> Optional[ModelInstance]:
        """轮询选择一个健康的端点"""
        online = [m for m in candidates if m.status == "ONLINE"]
        if not online:
            return None
        idx = self._round_robin_index % len(online)
        self._round_robin_index += 1
        return online[idx]


# 全局单例
model_manager = ModelManager()
