"""学情分析 API — 知识点热力图、学习行为、学困生预警"""
import logging
from typing import Optional
from fastapi import APIRouter, Depends, HTTPException, Query
from pydantic import BaseModel

from app.core.auth import get_current_user, UserContext
from app.services.analytics_service import (
    get_knowledge_mastery,
    update_knowledge_mastery,
    get_course_kp_mastery_summary,
    get_learning_behavior,
    record_behavior,
    get_course_behavior_summary,
    get_alerts,
    generate_alerts,
    resolve_alert,
    get_student_risk_summary,
)

logger = logging.getLogger("eval-svc.api.analytics")
router = APIRouter()


# ============================================================
# Request Models
# ============================================================

class MasteryUpdateRequest(BaseModel):
    user_id: int
    kp_id: int
    source_type: str = "quiz"  # quiz / lab / exam / assignment
    score: float


class BehaviorRecord(BaseModel):
    user_id: int
    course_id: int
    online_minutes: int = 0
    interactions: int = 0
    questions: int = 0
    experiments: int = 0
    logins: int = 0


# ============================================================
# 知识点掌握度
# ============================================================

@router.get("/analytics/knowledge/{user_id}")
async def query_knowledge_mastery(
    user_id: int,
    course_id: Optional[int] = Query(None),
):
    """获取学生知识点掌握度矩阵"""
    data = await get_knowledge_mastery(user_id, course_id)

    # 按掌握度分级统计
    weak = [d for d in data if d["mastery_level"] < 60]
    moderate = [d for d in data if 60 <= d["mastery_level"] < 80]
    strong = [d for d in data if d["mastery_level"] >= 80]

    return {
        "user_id": user_id,
        "total_kps": len(data),
        "avg_mastery": round(sum(d["mastery_level"] for d in data) / max(1, len(data)), 2),
        "weak": len(weak),
        "moderate": len(moderate),
        "strong": len(strong),
        "items": data,
    }


@router.put("/analytics/knowledge")
async def update_mastery(req: MasteryUpdateRequest):
    """更新知识点掌握度（答题/实验后调用）"""
    result = await update_knowledge_mastery(
        user_id=req.user_id,
        kp_id=req.kp_id,
        source_type=req.source_type,
        score=req.score,
    )
    return result


@router.get("/analytics/knowledge/course/{course_id}")
async def course_kp_summary(course_id: int):
    """课程知识点掌握度全景（教师视图）"""
    return await get_course_kp_mastery_summary(course_id)


# ============================================================
# 学习行为
# ============================================================

@router.get("/analytics/behavior/{user_id}")
async def query_behavior(
    user_id: int,
    course_id: Optional[int] = Query(None),
    days: int = Query(30, ge=1, le=365),
):
    """获取学生学习行为分析"""
    return await get_learning_behavior(user_id, course_id, days)


@router.post("/analytics/behavior")
async def submit_behavior(req: BehaviorRecord):
    """记录学习行为（前端定期上报）"""
    return await record_behavior(
        user_id=req.user_id,
        course_id=req.course_id,
        online_minutes=req.online_minutes,
        interactions=req.interactions,
        questions=req.questions,
        experiments=req.experiments,
        logins=req.logins,
    )


@router.get("/analytics/behavior/course/{course_id}")
async def course_behavior_summary(course_id: int, days: int = Query(7)):
    """课程行为摘要（教师视图）"""
    return await get_course_behavior_summary(course_id, days)


# ============================================================
# 学困生预警
# ============================================================

@router.get("/analytics/alerts")
async def query_alerts(
    course_id: Optional[int] = Query(None),
    alert_level: Optional[str] = Query(None, description="INFO / WARNING / CRITICAL"),
    resolved: Optional[bool] = Query(None),
):
    """查询预警列表"""
    alerts = await get_alerts(course_id, alert_level, resolved)
    return {
        "items": alerts,
        "total": len(alerts),
        "unresolved": len([a for a in alerts if not a["is_resolved"]]),
    }


@router.post("/analytics/alerts/generate/{course_id}")
async def trigger_alert_generation(course_id: int):
    """触发预警自动检测"""
    result = await generate_alerts(course_id)
    return result


@router.put("/analytics/alerts/{alert_id}/resolve")
async def resolve_alert_endpoint(
    alert_id: int,
    user: UserContext = Depends(get_current_user),
):
    """处理/关闭预警"""
    uid = user.user_id if user.is_authenticated() else 0
    try:
        return await resolve_alert(alert_id, uid)
    except ValueError as e:
        raise HTTPException(status_code=404, detail=str(e))


@router.get("/analytics/risk/{user_id}")
async def student_risk(
    user_id: int,
    course_id: int = Query(...),
):
    """学生风险画像"""
    return await get_student_risk_summary(user_id, course_id)


# ============================================================
# 综合仪表盘
# ============================================================

@router.get("/analytics")
async def dashboard(
    user_id: Optional[int] = Query(None),
    course_id: Optional[int] = Query(None),
    user: UserContext = Depends(get_current_user),
):
    """学情综合仪表盘"""
    uid = user_id or (user.user_id if user.is_authenticated() else 0)

    # 并行获取各项数据
    mastery = None
    behavior = None
    risk = None
    alerts = None

    if course_id and uid > 0:
        mastery = await get_knowledge_mastery(uid, course_id)
        behavior = await get_learning_behavior(uid, course_id, days=14)
        risk = await get_student_risk_summary(uid, course_id)

    if course_id and user.has_any_role("TEACHER", "ADMIN", "SUPER_ADMIN"):
        alerts = await get_alerts(course_id, resolved=False, limit=10)

    return {
        "user_id": uid,
        "course_id": course_id,
        "knowledge": {
            "total_items": len(mastery) if mastery else 0,
            "weak": len([d for d in mastery if d["mastery_level"] < 60]) if mastery else 0,
            "avg_mastery": round(sum(d["mastery_level"] for d in mastery) / max(1, len(mastery)), 2) if mastery else None,
        } if mastery else None,
        "behavior": behavior.get("summary") if behavior else None,
        "risk": risk,
        "alerts": alerts,
    }
