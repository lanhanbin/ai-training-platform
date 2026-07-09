"""Prompt 模板管理 — CRUD + 变量渲染 + 使用记录"""

import json
import logging
from datetime import datetime
from typing import List, Optional

from fastapi import APIRouter, Depends, HTTPException, Query
from pydantic import BaseModel

from app.core.auth import get_current_user, UserContext
from app.db.database import fetch_one, fetch_all, fetch_val, execute

logger = logging.getLogger("ai-svc.prompts")
router = APIRouter()


# ==================== 模型 ====================

class PromptVariable(BaseModel):
    name: str
    type: str = "text"  # text / number / select
    default: str = ""
    options: List[str] = []


class CreatePromptReq(BaseModel):
    templateName: str
    category: str  # CODE_HELP / REPORT_GEN / QUIZ / CREATIVE / GENERAL
    systemPrompt: str
    userPromptTemplate: str = ""
    variables: List[PromptVariable] = []
    modelRestriction: dict = None
    tags: List[str] = []
    visibility: str = "PRIVATE"  # PRIVATE / SHARED / PUBLIC


class UpdatePromptReq(BaseModel):
    templateName: Optional[str] = None
    category: Optional[str] = None
    systemPrompt: Optional[str] = None
    userPromptTemplate: Optional[str] = None
    variables: Optional[List[PromptVariable]] = None
    modelRestriction: Optional[dict] = None
    tags: Optional[List[str]] = None
    visibility: Optional[str] = None


class PromptVO(BaseModel):
    id: int
    creatorId: Optional[int]
    templateName: str
    category: str
    systemPrompt: str
    userPromptTemplate: str
    variables: List[PromptVariable]
    modelRestriction: Optional[dict]
    tags: List[str]
    useCount: int
    avgRating: Optional[float]
    visibility: str
    status: int
    createdAt: str
    updatedAt: str


class RenderPromptReq(BaseModel):
    templateId: int
    variables: dict = {}


class RateExecutionReq(BaseModel):
    executionId: int
    rating: int  # 1~5


def _row_to_prompt(row) -> PromptVO:
    vars_raw = row.get("variables")
    if isinstance(vars_raw, str):
        vars_raw = json.loads(vars_raw)
    variables = [PromptVariable(**v) for v in (vars_raw or [])]

    tags_raw = row.get("tags")
    if isinstance(tags_raw, str):
        tags_raw = json.loads(tags_raw)

    model_restriction = row.get("model_restriction")
    if isinstance(model_restriction, str):
        model_restriction = json.loads(model_restriction)

    return PromptVO(
        id=row["id"],
        creatorId=row.get("creator_id"),
        templateName=row["template_name"],
        category=row["category"],
        systemPrompt=row["system_prompt"],
        userPromptTemplate=row.get("user_prompt_template", ""),
        variables=variables,
        modelRestriction=model_restriction,
        tags=tags_raw or [],
        useCount=row.get("use_count", 0),
        avgRating=float(row["avg_rating"]) if row.get("avg_rating") else None,
        visibility=row.get("visibility", "PRIVATE"),
        status=row.get("status", 1),
        createdAt=row["created_at"].isoformat(),
        updatedAt=row["updated_at"].isoformat(),
    )


# ==================== CRUD ====================

@router.post("", response_model=PromptVO)
async def create_prompt(req: CreatePromptReq, user: UserContext = Depends(get_current_user)):
    """创建 Prompt 模板"""
    now = datetime.utcnow()
    row = await fetch_one(
        """INSERT INTO prompt_templates (creator_id, template_name, category, system_prompt,
           user_prompt_template, variables, model_restriction, tags, visibility, status, created_at, updated_at)
           VALUES ($1,$2,$3,$4,$5,$6::jsonb,$7::jsonb,$8::jsonb,$9,1,$10,$10) RETURNING *""",
        user.user_id, req.templateName, req.category, req.systemPrompt,
        req.userPromptTemplate,
        json.dumps([v.model_dump() for v in req.variables]),
        json.dumps(req.modelRestriction) if req.modelRestriction else None,
        json.dumps(req.tags),
        req.visibility,
        now,
    )
    if not row:
        raise HTTPException(500, "创建模板失败")
    logger.info(f"用户 {user.user_id} 创建 Prompt 模板 {row['id']}: {req.templateName}")
    return _row_to_prompt(row)


@router.get("", response_model=List[PromptVO])
async def list_prompts(
    user: UserContext = Depends(get_current_user),
    category: Optional[str] = Query(None),
    visibility: Optional[str] = Query(None),
    keyword: Optional[str] = Query(None),
    page: int = Query(1, ge=1),
    size: int = Query(20, ge=1, le=100),
):
    """查询 Prompt 模板列表"""
    conditions = ["status=1"]
    params = []
    idx = 1

    # 可见性过滤：自己的私有模板 + 共享/公开模板
    conditions.append(
        f"(creator_id=${idx} OR visibility IN ('SHARED','PUBLIC'))"
    )
    params.append(user.user_id)
    idx += 1

    if category:
        conditions.append(f"category=${idx}")
        params.append(category)
        idx += 1
    if visibility:
        conditions.append(f"visibility=${idx}")
        params.append(visibility)
        idx += 1
    if keyword:
        conditions.append(f"template_name ILIKE ${idx}")
        params.append(f"%{keyword}%")
        idx += 1

    offset = (page - 1) * size
    query_sql = f"SELECT * FROM prompt_templates WHERE {' AND '.join(conditions)} ORDER BY use_count DESC, created_at DESC LIMIT ${idx} OFFSET ${idx+1}"
    params.extend([size, offset])

    rows = await fetch_all(query_sql, *params)
    return [_row_to_prompt(r) for r in rows]


@router.get("/{template_id}", response_model=PromptVO)
async def get_prompt(template_id: int, user: UserContext = Depends(get_current_user)):
    """获取 Prompt 模板详情"""
    row = await fetch_one("SELECT * FROM prompt_templates WHERE id=$1 AND status=1", template_id)
    if not row:
        raise HTTPException(404, "模板不存在")
    return _row_to_prompt(row)


@router.put("/{template_id}", response_model=PromptVO)
async def update_prompt(
    template_id: int,
    req: UpdatePromptReq,
    user: UserContext = Depends(get_current_user),
):
    """更新 Prompt 模板（仅创建者）"""
    existing = await fetch_one("SELECT * FROM prompt_templates WHERE id=$1", template_id)
    if not existing:
        raise HTTPException(404, "模板不存在")
    if existing["creator_id"] != user.user_id:
        raise HTTPException(403, "只能修改自己创建的模板")

    now = datetime.utcnow()
    updates = ["updated_at=$1"]
    params = [now, template_id]
    idx = 3

    if req.templateName is not None:
        updates.append(f"template_name=${idx}")
        params.append(req.templateName)
        idx += 1
    if req.category is not None:
        updates.append(f"category=${idx}")
        params.append(req.category)
        idx += 1
    if req.systemPrompt is not None:
        updates.append(f"system_prompt=${idx}")
        params.append(req.systemPrompt)
        idx += 1
    if req.userPromptTemplate is not None:
        updates.append(f"user_prompt_template=${idx}")
        params.append(req.userPromptTemplate)
        idx += 1
    if req.variables is not None:
        updates.append(f"variables=${idx}::jsonb")
        params.append(json.dumps([v.model_dump() for v in req.variables]))
        idx += 1
    if req.modelRestriction is not None:
        updates.append(f"model_restriction=${idx}::jsonb")
        params.append(json.dumps(req.modelRestriction))
        idx += 1
    if req.tags is not None:
        updates.append(f"tags=${idx}::jsonb")
        params.append(json.dumps(req.tags))
        idx += 1
    if req.visibility is not None:
        updates.append(f"visibility=${idx}")
        params.append(req.visibility)
        idx += 1

    sql = f"UPDATE prompt_templates SET {', '.join(updates)} WHERE id=$2 RETURNING *"
    row = await fetch_one(sql, *params)
    return _row_to_prompt(row)


@router.delete("/{template_id}")
async def delete_prompt(template_id: int, user: UserContext = Depends(get_current_user)):
    """软删除 Prompt 模板"""
    existing = await fetch_one("SELECT * FROM prompt_templates WHERE id=$1", template_id)
    if not existing:
        raise HTTPException(404, "模板不存在")
    if existing["creator_id"] != user.user_id:
        raise HTTPException(403, "只能删除自己创建的模板")

    await execute("UPDATE prompt_templates SET status=0, updated_at=$1 WHERE id=$2",
                  datetime.utcnow(), template_id)
    logger.info(f"用户 {user.user_id} 删除 Prompt 模板 {template_id}")
    return {"ok": True}


# ==================== 渲染 & 使用 ====================

@router.post("/render")
async def render_prompt(req: RenderPromptReq):
    """渲染 Prompt 模板变量"""
    row = await fetch_one("SELECT * FROM prompt_templates WHERE id=$1 AND status=1", req.templateId)
    if not row:
        raise HTTPException(404, "模板不存在")

    system = row["system_prompt"]
    user_tpl = row.get("user_prompt_template", "")

    # 替换 {{variable}} 占位符
    for key, val in req.variables.items():
        placeholder = f"{{{{{key}}}}}"
        system = system.replace(placeholder, str(val))
        user_tpl = user_tpl.replace(placeholder, str(val))

    return {
        "templateId": req.templateId,
        "systemPrompt": system,
        "userPrompt": user_tpl,
    }


@router.post("/{template_id}/use")
async def use_prompt(template_id: int, user: UserContext = Depends(get_current_user)):
    """记录 Prompt 使用（增加 use_count）"""
    await execute(
        "UPDATE prompt_templates SET use_count = use_count + 1 WHERE id=$1",
        template_id,
    )
    return {"ok": True}


# ==================== 统计 ====================

@router.get("/categories/list")
async def list_categories():
    """获取所有 Prompt 类别"""
    rows = await fetch_all(
        "SELECT category, COUNT(*) as cnt FROM prompt_templates WHERE status=1 GROUP BY category ORDER BY cnt DESC"
    )
    return [{"category": r["category"], "count": r["cnt"]} for r in rows]
