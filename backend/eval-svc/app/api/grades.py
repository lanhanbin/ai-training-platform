"""成绩统计 API — 成绩录入、查询、总评、导出"""
import logging
from typing import Optional, List
from fastapi import APIRouter, Depends, HTTPException, Query
from fastapi.responses import StreamingResponse
from pydantic import BaseModel, Field
import io

from app.core.auth import get_current_user, UserContext, require_role
from app.services.grade_service import (
    record_grade,
    batch_record_grades,
    get_user_grades,
    get_course_grades,
    get_grade_summary,
    calculate_final_grade,
    get_course_final_grades,
)
from app.services.export_service import export_grades_to_bytes, get_export_logs

logger = logging.getLogger("eval-svc.api.grades")
router = APIRouter()


# ============================================================
# Request/Response Models
# ============================================================

class GradeEntry(BaseModel):
    user_id: int
    course_id: int
    category: str = Field(..., description="EXPERIMENT/ASSIGNMENT/EXAM/PROJECT/ATTENDANCE")
    source_id: int
    score: float
    max_score: float = 100.0
    weight: float = 100.0
    class_id: Optional[int] = None
    semester_id: Optional[int] = None
    source_title: str = ""
    comment: str = ""
    ai_graded: bool = False


class BatchGradeRequest(BaseModel):
    grades: List[GradeEntry]


class FinalGradeCalcRequest(BaseModel):
    user_id: int
    course_id: int
    class_id: Optional[int] = None


# ============================================================
# API 端点
# ============================================================

@router.post("/grades")
async def submit_grade(
    req: GradeEntry,
    user: UserContext = Depends(get_current_user),
):
    """录入单条成绩"""
    result = await record_grade(
        user_id=req.user_id,
        course_id=req.course_id,
        category=req.category,
        source_id=req.source_id,
        score=req.score,
        max_score=req.max_score,
        weight=req.weight,
        class_id=req.class_id,
        semester_id=req.semester_id,
        source_title=req.source_title,
        comment=req.comment,
        ai_graded=req.ai_graded,
        graded_by=user.user_id if user.is_authenticated() else None,
    )
    return result


@router.post("/grades/batch")
async def submit_batch_grades(
    req: BatchGradeRequest,
    user: UserContext = Depends(get_current_user),
):
    """批量录入成绩"""
    grades = []
    for g in req.grades:
        d = g.model_dump()
        d["graded_by"] = user.user_id if user.is_authenticated() else None
        grades.append(d)

    result = await batch_record_grades(grades)
    return result


@router.get("/grades")
async def query_grades(
    user_id: Optional[int] = Query(None, description="学生ID"),
    course_id: Optional[int] = Query(None),
    class_id: Optional[int] = Query(None),
    category: Optional[str] = Query(None),
    user: UserContext = Depends(get_current_user),
):
    """查询成绩（学生查自己/教师查全班）"""
    uid = user.user_id if user.is_authenticated() else 0

    if user_id and uid != user_id and not user.has_any_role("TEACHER", "ADMIN", "SUPER_ADMIN"):
        raise HTTPException(status_code=403, detail="无权查看他人成绩")

    target_uid = user_id or uid
    if course_id:
        grades = await get_user_grades(target_uid, course_id, class_id, category)
    else:
        grades = await get_user_grades(target_uid)

    return {"items": grades, "total": len(grades)}


@router.get("/grades/course/{course_id}")
async def query_course_grades(
    course_id: int,
    class_id: Optional[int] = Query(None),
    category: Optional[str] = Query(None),
):
    """教师查询课程成绩列表"""
    grades = await get_course_grades(course_id, class_id, category)
    return {"items": grades, "total": len(grades)}


@router.get("/grades/course/{course_id}/summary")
async def course_grade_summary(
    course_id: int,
    class_id: Optional[int] = Query(None),
):
    """课程成绩摘要统计（均值/中位数/及格率/分布）"""
    summary = await get_grade_summary(course_id, class_id)
    return summary


@router.post("/grades/final")
async def calc_final_grade(req: FinalGradeCalcRequest):
    """计算单个学生的课程总评"""
    result = await calculate_final_grade(
        user_id=req.user_id,
        course_id=req.course_id,
        class_id=req.class_id,
    )
    return result


@router.get("/grades/final/course/{course_id}")
async def query_final_grades(
    course_id: int,
    class_id: Optional[int] = Query(None),
):
    """查询课程总评列表（排名表）"""
    grades = await get_course_final_grades(course_id, class_id)
    return {"items": grades, "total": len(grades)}


@router.get("/grades/export/{course_id}")
async def export_grades(
    course_id: int,
    class_id: Optional[int] = Query(None),
    export_type: str = Query("COURSE"),
    user: UserContext = Depends(get_current_user),
):
    """导出成绩为 Excel 文件"""
    uid = user.user_id if user.is_authenticated() else None

    data = await export_grades_to_bytes(
        course_id=course_id,
        class_id=class_id,
        export_type=export_type,
        exported_by=uid,
    )

    filename = f"grades_course_{course_id}_{datetime.now().strftime('%Y%m%d')}.xlsx"
    from datetime import datetime

    return StreamingResponse(
        io.BytesIO(data),
        media_type="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        headers={"Content-Disposition": f'attachment; filename="{filename}"'},
    )


@router.get("/grades/exports/logs")
async def query_export_logs(
    course_id: Optional[int] = Query(None),
):
    """查询导出日志"""
    logs = await get_export_logs(course_id)
    return {"items": logs, "total": len(logs)}
