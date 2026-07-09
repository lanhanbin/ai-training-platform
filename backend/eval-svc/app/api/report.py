"""实验报告 API — AI 辅助批改 + 查重"""
import logging
from typing import Optional, List
from fastapi import APIRouter, Depends, HTTPException, Query
from pydantic import BaseModel, Field

from app.core.auth import get_current_user, UserContext
from app.services.ai_grading_service import (
    grade_by_ai,
    human_adjust_grading,
    get_grading_record,
    check_report_similarity,
    get_similarity_pair,
)

logger = logging.getLogger("eval-svc.api.report")
router = APIRouter()


# ============================================================
# Request/Response Models
# ============================================================

class AiGradeRequest(BaseModel):
    target_type: str = Field(..., description="目标类型: EXPERIMENT_REPORT / ASSIGNMENT / EXAM_ESSAY")
    target_id: int = Field(..., description="目标ID")
    content: str = Field(..., description="报告/作业内容", min_length=10, max_length=50000)
    title: str = Field("", description="标题")


class DimensionScore(BaseModel):
    dim: str
    score: float
    comment: str = ""


class AiGradeResponse(BaseModel):
    target_type: str
    target_id: int
    score: float
    dimensions: List[DimensionScore]
    feedback: str
    confidence: float
    ai_graded: bool


class HumanAdjustRequest(BaseModel):
    grading_id: int
    human_score: float = Field(..., ge=0, le=100)
    human_comment: str = ""


class SimilarReport(BaseModel):
    report_id: int
    user_id: int
    similarity: float
    overlap_count: int
    is_plagiarism: bool


class SimilarityResult(BaseModel):
    report_id: int
    similar_reports: List[SimilarReport]
    plagiarism_count: int
    total_checked: int


# ============================================================
# API 端点
# ============================================================

@router.post("/report", response_model=AiGradeResponse)
async def grade_report(
    req: AiGradeRequest,
    user: UserContext = Depends(get_current_user),
):
    """AI 辅助批改 — 调用 ai-svc 对报告按多维度语义评分

    评分维度: 完整性、准确性、深度、结构
    支持人工二次调整（通过 PUT /eval/grading/{id}/adjust）
    """
    uid = user.user_id if user.is_authenticated() else 0

    result = await grade_by_ai(
        user_id=uid,
        target_type=req.target_type,
        target_id=req.target_id,
        content=req.content,
        title=req.title,
    )

    dimensions = [
        DimensionScore(**d) for d in result.get("dimensions", [])
    ]

    return AiGradeResponse(
        target_type=result["target_type"],
        target_id=result["target_id"],
        score=result["score"],
        dimensions=dimensions,
        feedback=result["feedback"],
        confidence=result.get("confidence", 0.5),
        ai_graded=result["ai_graded"],
    )


@router.get("/report/grading")
async def get_grading(
    target_type: str = Query(..., description="目标类型"),
    target_id: int = Query(..., description="目标ID"),
    user: UserContext = Depends(get_current_user),
):
    """查询批改记录"""
    uid = user.user_id if user.is_authenticated() else 0
    record = await get_grading_record(target_type, target_id, uid)
    if not record:
        return {"found": False}
    return {"found": True, "record": record}


@router.put("/report/grading/{grading_id}/adjust")
async def adjust_grading(
    grading_id: int,
    req: HumanAdjustRequest,
    user: UserContext = Depends(get_current_user),
):
    """人工调整 AI 评分"""
    uid = user.user_id if user.is_authenticated() else 0
    try:
        result = await human_adjust_grading(
            grading_id=grading_id,
            human_score=req.human_score,
            human_comment=req.human_comment,
            grader_id=uid,
        )
        return result
    except ValueError as e:
        raise HTTPException(status_code=404, detail=str(e))


@router.get("/report/similarity/{report_id}", response_model=SimilarityResult)
async def check_similarity(
    report_id: int,
):
    """报告查重 — 计算与其他报告的 Jaccard 句粒度相似度

    查重阈值: 75% 以上标记为疑似抄袭
    结果自动持久化到 report_similarity 表
    """
    result = await check_report_similarity(report_id)

    similar_reports = [
        SimilarReport(**r) for r in result["similar_reports"]
    ]

    return SimilarityResult(
        report_id=result["report_id"],
        similar_reports=similar_reports,
        plagiarism_count=result["plagiarism_count"],
        total_checked=result["total_checked"],
    )


@router.get("/report/similarity/pair")
async def get_pair_similarity(
    report_a_id: int = Query(...),
    report_b_id: int = Query(...),
):
    """查询两份报告之间的相似度详情"""
    result = await get_similarity_pair(report_a_id, report_b_id)
    if not result:
        return {"found": False}
    return {"found": True, **result}
