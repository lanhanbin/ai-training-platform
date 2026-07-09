"""模型对话推理 — 支持单模型和多模型并行 SSE 流式输出，带会话持久化

集成 vLLM Client 进行真实推理，模型路由通过 ModelManager。
支持 session_id 关联，自动将对话消息持久化到 chat_sessions/chat_messages 表。
"""

from fastapi import APIRouter, HTTPException, Depends
from pydantic import BaseModel
from typing import List, Optional
import json
import logging
import asyncio
from datetime import datetime

from sse_starlette.sse import EventSourceResponse

from app.services.model_manager import model_manager
from app.services.vllm_client import vllm_client
from app.core.auth import get_current_user, UserContext
from app.db.database import fetch_one, execute

logger = logging.getLogger("ai-svc.chat")
router = APIRouter()


class ChatMessage(BaseModel):
    role: str
    content: str


class ChatRequest(BaseModel):
    model: str
    messages: List[ChatMessage]
    session_id: Optional[int] = None
    stream: bool = True
    temperature: Optional[float] = 0.7
    max_tokens: Optional[int] = 4096


class ParallelChatRequest(BaseModel):
    models: List[str]
    messages: List[ChatMessage]
    session_id: Optional[int] = None
    stream: bool = True
    temperature: Optional[float] = 0.7


async def _save_message(
    session_id: int,
    role: str,
    content: str,
    model_id: Optional[int] = None,
    token_count: int = 0,
    response_time_ms: Optional[int] = None,
    reasoning_content: Optional[str] = None,
    metadata: dict = None,
):
    """持久化单条消息到 chat_messages 表（静默失败 — 不影响对话流）"""
    try:
        row = await execute(
            """INSERT INTO chat_messages (session_id, role, model_id, content, token_count, response_time_ms, reasoning_content, metadata, created_at)
               VALUES ($1,$2,$3,$4,$5,$6,$7,$8::jsonb,$9)""",
            session_id, role, model_id, content, token_count,
            response_time_ms, reasoning_content,
            json.dumps(metadata or {}),
            datetime.utcnow(),
        )
        # 更新会话计数
        await execute(
            "UPDATE chat_sessions SET total_messages = total_messages + 1, updated_at=$2 WHERE id=$1",
            session_id, datetime.utcnow(),
        )
    except Exception as e:
        logger.warning(f"消息持久化失败（非致命）: {e}")


async def _verify_session(session_id: int, user_id: int) -> bool:
    """验证会话归属"""
    try:
        row = await fetch_one(
            "SELECT id FROM chat_sessions WHERE id=$1 AND user_id=$2",
            session_id, user_id,
        )
        return row is not None
    except Exception:
        return False


# ==================== 单模型对话 ====================

@router.post("/chat")
async def chat(req: ChatRequest, user: UserContext = Depends(get_current_user)):
    """单模型对话（SSE 流式），支持 session 持久化"""

    model = model_manager.get_model(req.model)
    if not model:
        raise HTTPException(
            status_code=400,
            detail=f"模型 '{req.model}' 不可用。可用模型: {model_manager.online_model_names()}"
        )

    if model.status != "ONLINE":
        raise HTTPException(
            status_code=503,
            detail=f"模型 '{req.model}' 当前状态: {model.status}"
        )

    # 验证 session 归属
    session_ok = False
    if req.session_id and user.is_authenticated():
        session_ok = await _verify_session(req.session_id, user.user_id)

    # 保存用户消息
    user_content = req.messages[-1].content if req.messages else ""
    if session_ok and user_content:
        await _save_message(req.session_id, "USER", user_content)

    messages = [{"role": m.role, "content": m.content} for m in req.messages]
    temperature = req.temperature if req.temperature is not None else model.temperature
    max_tokens = req.max_tokens if req.max_tokens is not None else model.max_tokens
    session_id = req.session_id

    async def stream():
        full_response = ""
        reasoning = ""
        t_start = datetime.utcnow()
        try:
            async for chunk in vllm_client.chat_stream(
                endpoint_url=model.endpoint_url,
                model_name=model.model_name,
                messages=messages,
                temperature=temperature,
                max_tokens=max_tokens,
            ):
                yield chunk
                # 累积响应文本用于持久化
                if chunk.startswith("data: ") and chunk.strip() != "data: [DONE]":
                    try:
                        data = json.loads(chunk[6:].strip())
                        choices = data.get("choices", [])
                        if choices:
                            delta = choices[0].get("delta", {})
                            full_response += delta.get("content", "")
                            reasoning += delta.get("reasoning_content", "")
                    except json.JSONDecodeError:
                        pass

            yield "data: [DONE]\n\n"

            # 持久化助手回复
            elapsed = int((datetime.utcnow() - t_start).total_seconds() * 1000)
            if session_ok and full_response:
                await _save_message(
                    session_id, "ASSISTANT", full_response,
                    response_time_ms=elapsed,
                    reasoning_content=reasoning.strip() or None,
                    token_count=len(full_response.split()),
                )
        except Exception as e:
            logger.error(f"推理异常: {e}")
            yield f"data: {json.dumps({'error': str(e)})}\n\n"
            yield "data: [DONE]\n\n"

    return EventSourceResponse(stream())


# ==================== 多模型并行对话 ====================

@router.post("/chat/parallel")
async def chat_parallel(req: ParallelChatRequest, user: UserContext = Depends(get_current_user)):
    """多模型并行对话（SSE 多路流式），支持 session 持久化"""

    # 验证所有模型
    models = []
    for model_name in req.models:
        model = model_manager.get_model(model_name)
        if not model:
            raise HTTPException(400, detail=f"模型 '{model_name}' 不可用")
        if model.status != "ONLINE":
            raise HTTPException(503, detail=f"模型 '{model_name}' 状态: {model.status}")
        models.append(model)

    messages = [{"role": m.role, "content": m.content} for m in req.messages]
    temperature = req.temperature if req.temperature is not None else 0.7
    session_id = req.session_id

    # 验证 session
    session_ok = False
    if session_id and user.is_authenticated():
        session_ok = await _verify_session(session_id, user.user_id)

    # 保存用户消息
    user_content = req.messages[-1].content if req.messages else ""
    if session_ok and user_content:
        await _save_message(session_id, "USER", user_content)

    async def stream():
        model_responses = {}  # model_name → full_text
        t_start = datetime.utcnow()
        try:
            async def stream_model(model):
                full_text = ""
                async for chunk in vllm_client.chat_stream(
                    endpoint_url=model.endpoint_url,
                    model_name=model.model_name,
                    messages=messages,
                    temperature=temperature,
                    max_tokens=model.max_tokens,
                ):
                    if chunk.startswith("data: ") and chunk.strip() != "data: [DONE]":
                        try:
                            data = json.loads(chunk[6:].strip())
                            choices = data.get("choices", [])
                            if choices:
                                delta = choices[0].get("delta", {})
                                full_text += delta.get("content", "")
                            data["_model"] = model.model_name
                            yield f"data: {json.dumps(data, ensure_ascii=False)}\n\n"
                        except json.JSONDecodeError:
                            yield chunk
                    elif chunk.strip() == "data: [DONE]":
                        yield f"data: {json.dumps({'model': model.model_name, 'done': True})}\n\n"
                    else:
                        yield chunk
                model_responses[model.model_name] = full_text

            queues = [asyncio.Queue() for _ in models]

            async def feed_to_queue(gen, q):
                async for chunk in gen:
                    await q.put(chunk)
                await q.put(None)

            feeders = [asyncio.create_task(feed_to_queue(stream_model(m), q))
                      for m, q in zip(models, queues)]

            active = len(queues)
            completed = 0
            while completed < active:
                for q in queues:
                    try:
                        chunk = q.get_nowait()
                        if chunk is None:
                            completed += 1
                        else:
                            yield chunk
                    except asyncio.QueueEmpty:
                        pass
                await asyncio.sleep(0.01)

            for f in feeders:
                f.cancel()

            yield "data: [DONE]\n\n"

            # 持久化各模型回复
            elapsed = int((datetime.utcnow() - t_start).total_seconds() * 1000)
            if session_ok:
                for m in models:
                    text = model_responses.get(m.model_name, "")
                    if text:
                        await _save_message(
                            session_id, "ASSISTANT", text,
                            response_time_ms=elapsed,
                            token_count=len(text.split()),
                        )
        except Exception as e:
            logger.error(f"并行推理异常: {e}")
            yield f"data: {json.dumps({'error': str(e)})}\n\n"
            yield "data: [DONE]\n\n"

    return EventSourceResponse(stream())
