"""代码评测 API — Docker沙箱执行 + 输出比对"""
import logging
from typing import Optional, List
from fastapi import APIRouter, Depends, HTTPException
from pydantic import BaseModel, Field

from app.core.auth import get_current_user, UserContext
from app.services.code_eval_service import (
    evaluate_code,
    get_eval_history,
    get_instance_eval_summary,
)

logger = logging.getLogger("eval-svc.api.code")
router = APIRouter()


# ============================================================
# Request/Response Models
# ============================================================

class TestCase(BaseModel):
    input: str = ""
    expected: str = ""
    match: str = "exact"  # exact / contains


class CodeEvalRequest(BaseModel):
    code: str = Field(..., description="源代码", min_length=1, max_length=50000)
    language: str = Field("python", description="编程语言: python / javascript")
    experiment_instance_id: int = Field(..., description="实验实例ID")
    test_cases: List[TestCase] = Field(default_factory=list, description="测试用例列表")


class TestCaseResult(BaseModel):
    passed: bool
    output: str
    expected: str
    error: str = ""
    duration_ms: int = 0


class CodeEvalResponse(BaseModel):
    passed: bool
    score: float
    total_tests: int
    passed_tests: int
    details: List[TestCaseResult]
    execution_time_ms: int = 0


# ============================================================
# API 端点
# ============================================================

@router.post("/code", response_model=CodeEvalResponse)
async def evaluate_code_endpoint(
    req: CodeEvalRequest,
    user: UserContext = Depends(get_current_user),
):
    """代码评测 — 在安全沙箱中执行代码并比对测试用例输出

    支持 Python 和 JavaScript。每个测试用例独立执行，
    根据 match 模式（exact/contains）比对 actual vs expected。
    评测结果自动持久化到 code_evaluations 表。
    """
    uid = user.user_id if user.is_authenticated() else 0

    result = await evaluate_code(
        user_id=uid,
        experiment_instance_id=req.experiment_instance_id,
        code=req.code,
        language=req.language,
        test_cases=[tc.model_dump() for tc in req.test_cases],
    )

    # 类型转换
    details = []
    for d in result["details"]:
        details.append(TestCaseResult(
            passed=d["passed"],
            output=d["output"],
            expected=d.get("expected", ""),
            error=d.get("error", ""),
            duration_ms=d.get("duration_ms", 0),
        ))

    return CodeEvalResponse(
        passed=result["passed"],
        score=result["score"],
        total_tests=result["total_tests"],
        passed_tests=result["passed_tests"],
        details=details,
        execution_time_ms=result.get("execution_time_ms", 0),
    )


@router.get("/code/history/{instance_id}")
async def get_eval_history_endpoint(
    instance_id: int,
    limit: int = 20,
    user: UserContext = Depends(get_current_user),
):
    """查询实验实例的代码评测历史"""
    uid = user.user_id if user.is_authenticated() else 0
    history = await get_eval_history(instance_id, uid, limit)
    return {"items": history, "total": len(history)}


@router.get("/code/summary/{instance_id}")
async def get_eval_summary_endpoint(
    instance_id: int,
):
    """获取实例的评测汇总"""
    summary = await get_instance_eval_summary(instance_id)
    return summary
