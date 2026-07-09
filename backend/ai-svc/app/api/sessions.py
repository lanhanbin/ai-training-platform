"""对话会话管理 — chat_sessions / chat_messages CRUD"""

import json
import logging
from datetime import datetime
from typing import List, Optional

from fastapi import APIRouter, Depends, HTTPException, Query
from pydantic import BaseModel

from app.core.auth import get_current_user, UserContext
from app.db.database import fetch_one, fetch_all, fetch_val, execute

logger = logging.getLogger("ai-svc.sessions")
router = APIRouter()


# ==================== 请求/响应模型 ====================

class CreateSessionReq(BaseModel):
    title: str = "新对话"
    model_ids: List[int] = []
    session_type: str = "FREE_CHAT"  # FREE_CHAT / EXPERIMENT / AI_ASSISTANT / AGENT_TEST / MODEL_COMPARE
    experiment_instance_id: Optional[int] = None


class UpdateSessionReq(BaseModel):
    title: Optional[str] = None
    status: Optional[str] = None  # ACTIVE / ARCHIVED


class SessionVO(BaseModel):
    id: int
    userId: int
    title: str
    modelIds: List[int]
    sessionType: str
    experimentInstanceId: Optional[int]
    totalMessages: int
    totalTokens: int
    status: str
    createdAt: str
    updatedAt: str


class MessageVO(BaseModel):
    id: int
    sessionId: int
    role: str
    modelId: Optional[int]
    content: str
    tokenCount: int
    responseTimeMs: Optional[int]
    reasoningContent: Optional[str]
    metadata: dict
    createdAt: str


class SessionDetailVO(SessionVO):
    messages: List[MessageVO] = []


def _row_to_session(row) -> SessionVO:
    return SessionVO(
        id=row["id"],
        userId=row["user_id"],
        title=row["title"],
        modelIds=json.loads(row["model_ids"]) if isinstance(row["model_ids"], str) else (row["model_ids"] or []),
        sessionType=row["session_type"],
        experimentInstanceId=row.get("experiment_instance_id"),
        totalMessages=row.get("total_messages", 0),
        totalTokens=row.get("total_tokens", 0),
        status=row.get("status", "ACTIVE"),
        createdAt=row["created_at"].isoformat(),
        updatedAt=row["updated_at"].isoformat(),
    )


def _row_to_message(row) -> MessageVO:
    return MessageVO(
        id=row["id"],
        sessionId=row["session_id"],
        role=row["role"],
        modelId=row.get("model_id"),
        content=row["content"],
        tokenCount=row.get("token_count", 0),
        responseTimeMs=row.get("response_time_ms"),
        reasoningContent=row.get("reasoning_content"),
        metadata=json.loads(row["metadata"]) if isinstance(row.get("metadata"), str) else (row.get("metadata") or {}),
        createdAt=row["created_at"].isoformat(),
    )


# ==================== 会话 CRUD ====================

@router.post("", response_model=SessionVO)
async def create_session(req: CreateSessionReq, user: UserContext = Depends(get_current_user)):
    """创建新对话会话"""
    now = datetime.utcnow()
    row = await fetch_one(
        """INSERT INTO chat_sessions (user_id, title, model_ids, session_type, experiment_instance_id, status, created_at, updated_at)
           VALUES ($1,$2,$3::jsonb,$4,$5,'ACTIVE',$6,$6) RETURNING *""",
        user.user_id, req.title, json.dumps(req.model_ids), req.session_type, req.experiment_instance_id, now,
    )
    if not row:
        raise HTTPException(500, "创建会话失败")
    logger.info(f"用户 {user.user_id} 创建会话 {row['id']}: {req.title}")
    return _row_to_session(row)


@router.get("", response_model=List[SessionVO])
async def list_sessions(
    user: UserContext = Depends(get_current_user),
    session_type: Optional[str] = Query(None),
    page: int = Query(1, ge=1),
    size: int = Query(20, ge=1, le=100),
):
    """获取当前用户的会话列表"""
    offset = (page - 1) * size
    if session_type:
        rows = await fetch_all(
            "SELECT * FROM chat_sessions WHERE user_id=$1 AND session_type=$2 ORDER BY updated_at DESC LIMIT $3 OFFSET $4",
            user.user_id, session_type, size, offset,
        )
    else:
        rows = await fetch_all(
            "SELECT * FROM chat_sessions WHERE user_id=$1 ORDER BY updated_at DESC LIMIT $2 OFFSET $3",
            user.user_id, size, offset,
        )
    return [_row_to_session(r) for r in rows]


@router.get("/{session_id}", response_model=SessionDetailVO)
async def get_session(session_id: int, user: UserContext = Depends(get_current_user)):
    """获取会话详情（含消息列表）"""
    row = await fetch_one("SELECT * FROM chat_sessions WHERE id=$1 AND user_id=$2", session_id, user.user_id)
    if not row:
        raise HTTPException(404, "会话不存在")
    session = _row_to_session(row)

    # 获取消息列表
    msg_rows = await fetch_all(
        "SELECT * FROM chat_messages WHERE session_id=$1 ORDER BY created_at ASC LIMIT 200",
        session_id,
    )
    messages = [_row_to_message(m) for m in msg_rows]

    return SessionDetailVO(
        **session.model_dump(),
        messages=messages,
    )


@router.put("/{session_id}", response_model=SessionVO)
async def update_session(
    session_id: int,
    req: UpdateSessionReq,
    user: UserContext = Depends(get_current_user),
):
    """更新会话（重命名/归档）"""
    existing = await fetch_one("SELECT * FROM chat_sessions WHERE id=$1 AND user_id=$2", session_id, user.user_id)
    if not existing:
        raise HTTPException(404, "会话不存在")

    now = datetime.utcnow()
    if req.title is not None:
        await execute("UPDATE chat_sessions SET title=$1, updated_at=$2 WHERE id=$3", req.title, now, session_id)
    if req.status is not None:
        await execute("UPDATE chat_sessions SET status=$1, updated_at=$2 WHERE id=$3", req.status, now, session_id)

    row = await fetch_one("SELECT * FROM chat_sessions WHERE id=$1", session_id)
    return _row_to_session(row)


@router.delete("/{session_id}")
async def delete_session(session_id: int, user: UserContext = Depends(get_current_user)):
    """删除会话（级联删除消息）"""
    existing = await fetch_one("SELECT * FROM chat_sessions WHERE id=$1 AND user_id=$2", session_id, user.user_id)
    if not existing:
        raise HTTPException(404, "会话不存在")
    await execute("DELETE FROM chat_sessions WHERE id=$1", session_id)
    logger.info(f"用户 {user.user_id} 删除会话 {session_id}")
    return {"ok": True}


# ==================== 消息操作 ====================

@router.get("/{session_id}/messages", response_model=List[MessageVO])
async def get_messages(
    session_id: int,
    user: UserContext = Depends(get_current_user),
    before_id: Optional[int] = Query(None),
    limit: int = Query(50, le=200),
):
    """获取会话消息（支持分页加载更早的消息）"""
    session = await fetch_one("SELECT id FROM chat_sessions WHERE id=$1 AND user_id=$2", session_id, user.user_id)
    if not session:
        raise HTTPException(404, "会话不存在")

    if before_id:
        rows = await fetch_all(
            "SELECT * FROM chat_messages WHERE session_id=$1 AND id < $2 ORDER BY created_at DESC LIMIT $3",
            session_id, before_id, limit,
        )
        rows.reverse()  # 返回正序
    else:
        rows = await fetch_all(
            "SELECT * FROM chat_messages WHERE session_id=$1 ORDER BY created_at ASC LIMIT $2",
            session_id, limit,
        )
    return [_row_to_message(r) for r in rows]
