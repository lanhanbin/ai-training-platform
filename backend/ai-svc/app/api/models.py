"""模型管理 API — 查询、同步、健康检查"""

from fastapi import APIRouter, HTTPException
from typing import Optional
from app.services.model_manager import model_manager
from app.services.vllm_client import vllm_client
import logging

logger = logging.getLogger("ai-svc.models-api")
router = APIRouter()


@router.get("/models")
async def list_models():
    """获取所有模型列表"""
    models = model_manager.list_models()
    return {
        "data": [
            {
                "id": m.model_name,
                "name": m.display_name,
                "vendor": m.provider_name,
                "provider": m.provider_name,
                "modelSize": m.model_size,
                "status": m.status.lower(),
                "gpuRequired": m.gpu_required,
                "gpuMemoryGb": m.gpu_memory_gb,
                "maxTokens": m.max_tokens,
                "supportedTasks": m.supported_tasks,
            }
            for m in models
        ]
    }


@router.get("/models/online")
async def list_online_models():
    """获取运行中的模型"""
    models = model_manager.list_online_models()
    return {"data": [m.model_name for m in models], "count": len(models)}


@router.get("/models/{model_name}")
async def get_model(model_name: str):
    """获取模型详情"""
    model = model_manager.get_model(model_name)
    if not model:
        raise HTTPException(status_code=404, detail=f"模型 '{model_name}' 未找到")
    return {
        "data": {
            "id": model.model_name,
            "name": model.display_name,
            "endpointUrl": model.endpoint_url,
            "status": model.status.lower(),
            "modelSize": model.model_size,
            "gpuMemoryGb": model.gpu_memory_gb,
            "maxTokens": model.max_tokens,
            "temperature": model.temperature,
            "supportedTasks": model.supported_tasks,
        }
    }


@router.get("/models/{model_name}/health")
async def check_model_health(model_name: str):
    """检查单个模型健康状态"""
    model = model_manager.get_model(model_name)
    if not model:
        raise HTTPException(status_code=404, detail=f"模型 '{model_name}' 未找到")

    is_healthy = await vllm_client.check_health(model.endpoint_url)
    status = "online" if is_healthy else "offline"
    model_manager.update_status(model_name, status.upper())

    return {
        "data": {
            "modelName": model_name,
            "status": status,
            "endpointUrl": model.endpoint_url,
        }
    }


@router.post("/models/sync")
async def sync_models():
    """
    同步模型状态 — 从 vLLM 端点拉取实际模型列表并更新状态

    当前版本: 从内存中的端点列表同步，标记运行中的模型
    后续版本: 从 PostgreSQL model_instances 表读取端点并同步
    """
    models = model_manager.list_models()
    results = {"online": [], "offline": [], "total": len(models)}

    for model in models:
        is_healthy = await vllm_client.check_health(model.endpoint_url)
        if is_healthy:
            model_manager.update_status(model.model_name, "ONLINE")
            results["online"].append(model.model_name)
        else:
            model_manager.update_status(model.model_name, "OFFLINE")
            results["offline"].append(model.model_name)

    return {"data": results}


# ==================== 启动时模型初始化 ====================

async def init_models_from_config():
    """
    从配置/vLLM端点初始化模型列表
    在应用启动时调用

    当前: 从 dev.yml 中定义的 vLLM 端点自动发现
    后续: 从 PostgreSQL model_instances 表加载
    """
    # vLLM Mock 端点 (来自 docker-compose dev.yml)
    vllm_endpoints = [
        "http://localhost:8000",
    ]

    all_models = []
    for endpoint in vllm_endpoints:
        discovered = await vllm_client.discover_models(endpoint)
        for model_id in discovered:
            all_models.append({
                "id": len(all_models) + 1,
                "model_name": model_id,
                "display_name": model_id,
                "endpoint_url": endpoint,
                "provider_name": "vLLM",
                "status": "ONLINE",
                "supported_tasks": ["chat"],
            })

    if not all_models:
        # 回退：加载硬编码默认模型（无 vLLM 时开发用）
        logger.warning("未发现 vLLM 端点，加载默认模型列表")
        all_models = [
            {"id": 1, "model_name": "deepseek-v2", "display_name": "DeepSeek V2",
             "endpoint_url": "http://localhost:8000", "provider_name": "DeepSeek",
             "status": "ONLINE", "model_size": "236B", "supported_tasks": ["chat", "code", "reasoning"]},
            {"id": 2, "model_name": "qwen-7b", "display_name": "Qwen 7B",
             "endpoint_url": "http://localhost:8000", "provider_name": "Alibaba",
             "status": "ONLINE", "model_size": "7B", "supported_tasks": ["chat", "chinese"]},
            {"id": 3, "model_name": "chatglm3-6b", "display_name": "ChatGLM3 6B",
             "endpoint_url": "http://localhost:8000", "provider_name": "ZhipuAI",
             "status": "ONLINE", "model_size": "6B", "supported_tasks": ["chat", "chinese"]},
        ]

    model_manager.load_from_list(all_models)
    logger.info(f"模型初始化完成: {model_manager.model_names()}")
