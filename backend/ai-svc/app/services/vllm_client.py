"""
vLLM 客户端 — 封装与 vLLM 推理服务的通信

vLLM 提供 OpenAI 兼容的 /v1/chat/completions 和 /v1/models 接口，
本模块封装连接管理、模型发现、流式推理和健康检查。
"""

import json
import logging
from dataclasses import dataclass, field
from typing import AsyncIterator, Dict, List, Optional
from datetime import datetime

import httpx

logger = logging.getLogger("ai-svc.vllm")


@dataclass
class VllmEndpoint:
    """vLLM 推理服务端点"""
    url: str                          # http://host:8000
    status: str = "unknown"           # online / offline / loading / error
    models: List[str] = field(default_factory=list)
    last_health_check: Optional[datetime] = None
    error_message: str = ""


@dataclass
class ModelInfo:
    """从 vLLM 发现的模型信息"""
    model_id: str                     # deepseek-v2-chat
    endpoint_url: str                 # http://host:8000
    max_tokens: int = 4096
    status: str = "online"


class VllmClient:
    """
    vLLM 推理服务客户端

    使用方式:
        client = VllmClient()
        model = await client.discover_model("http://10.0.1.100:8000")
        async for chunk in client.chat_stream(model.endpoint_url, "qwen-7b", messages):
            ...
    """

    def __init__(self, timeout: float = 60.0):
        self.timeout = timeout
        self._endpoints: Dict[str, VllmEndpoint] = {}

    # ==================== 模型发现 ====================

    async def discover_models(self, endpoint_url: str) -> List[str]:
        """
        查询 vLLM 端点提供的模型列表
        GET /v1/models -> OpenAI 兼容响应
        """
        try:
            async with httpx.AsyncClient(timeout=self.timeout) as client:
                resp = await client.get(f"{endpoint_url}/v1/models")
                if resp.status_code == 200:
                    data = resp.json()
                    models = [m["id"] for m in data.get("data", [])]
                    logger.info(f"发现端点 {endpoint_url} 的模型: {models}")
                    return models
                else:
                    logger.warning(f"查询 {endpoint_url}/v1/models 失败: HTTP {resp.status_code}")
                    return []
        except httpx.RequestError as e:
            logger.warning(f"连接 {endpoint_url} 失败: {e}")
            return []

    # ==================== 流式推理 ====================

    async def chat_stream(
        self,
        endpoint_url: str,
        model_name: str,
        messages: List[Dict[str, str]],
        temperature: float = 0.7,
        max_tokens: int = 4096,
    ) -> AsyncIterator[str]:
        """
        SSE 流式推理
        POST /v1/chat/completions (stream=true)
        Yields: SSE data chunks (text content)
        """
        payload = {
            "model": model_name,
            "messages": messages,
            "temperature": temperature,
            "max_tokens": max_tokens,
            "stream": True,
        }

        try:
            async with httpx.AsyncClient(timeout=httpx.Timeout(self.timeout)) as client:
                async with client.stream(
                    "POST",
                    f"{endpoint_url}/v1/chat/completions",
                    json=payload,
                    headers={"Content-Type": "application/json"},
                ) as resp:
                    if resp.status_code != 200:
                        error_body = await resp.aread()
                        logger.error(f"vLLM 推理请求失败: HTTP {resp.status_code}, {error_body[:500]}")
                        yield f"data: {json.dumps({'error': f'Inference error: HTTP {resp.status_code}'})}\n\n"
                        yield "data: [DONE]\n\n"
                        return

                    async for line in resp.aiter_lines():
                        if not line or line.startswith(":"):
                            continue
                        yield line + "\n"

        except httpx.RequestError as e:
            logger.error(f"连接 vLLM 端点 {endpoint_url} 失败: {e}")
            yield f"data: {json.dumps({'error': f'Connection error: {str(e)}'})}\n\n"
            yield "data: [DONE]\n\n"

    # ==================== 同步推理 (非流式) ====================

    async def chat_complete(
        self,
        endpoint_url: str,
        model_name: str,
        messages: List[Dict[str, str]],
        temperature: float = 0.7,
        max_tokens: int = 4096,
    ) -> Optional[str]:
        """非流式推理，返回完整文本"""
        payload = {
            "model": model_name,
            "messages": messages,
            "temperature": temperature,
            "max_tokens": max_tokens,
            "stream": False,
        }

        try:
            async with httpx.AsyncClient(timeout=self.timeout) as client:
                resp = await client.post(
                    f"{endpoint_url}/v1/chat/completions",
                    json=payload,
                )
                if resp.status_code == 200:
                    data = resp.json()
                    return data["choices"][0]["message"]["content"]
                else:
                    logger.error(f"vLLM 推理失败: HTTP {resp.status_code}")
                    return None
        except httpx.RequestError as e:
            logger.error(f"连接 vLLM 失败: {e}")
            return None

    # ==================== 健康检查 ====================

    async def check_health(self, endpoint_url: str) -> bool:
        """
        检查 vLLM 端点是否可用
        GET /health 或 GET /v1/models
        """
        try:
            async with httpx.AsyncClient(timeout=5.0) as client:
                resp = await client.get(f"{endpoint_url}/health")
                if resp.status_code == 200:
                    return True
                # 备用：尝试 /v1/models
                resp2 = await client.get(f"{endpoint_url}/v1/models")
                return resp2.status_code == 200
        except Exception:
            return False

    async def check_all_endpoints(self, endpoints: List[str]) -> List[VllmEndpoint]:
        """批量检查所有端点健康状态"""
        results = []
        for url in endpoints:
            ep = VllmEndpoint(url=url)
            ep.last_health_check = datetime.now()

            is_healthy = await self.check_health(url)
            if is_healthy:
                ep.status = "online"
                ep.models = await self.discover_models(url)
            else:
                ep.status = "offline"
                ep.error_message = "健康检查失败"

            results.append(ep)
        return results


# 全局单例
vllm_client = VllmClient()
