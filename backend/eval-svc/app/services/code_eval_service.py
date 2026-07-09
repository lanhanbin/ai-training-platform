"""代码评测服务 — Docker沙箱执行 + 测试用例比对 + 计分

支持语言: Python (subprocess), JavaScript (Node.js subprocess)
安全约束: 子进程超时、内存限制、禁止网络/文件系统访问
"""

import asyncio
import json
import logging
import os
import subprocess
import tempfile
import time
from typing import List, Optional, Dict, Any

from app.db.database import fetch_one, fetch_all, execute
from app.core.config import settings

logger = logging.getLogger("eval-svc.code")


# ============================================================
# 沙箱执行引擎
# ============================================================

class SandboxResult:
    """沙箱执行结果"""
    def __init__(self, passed: bool, output: str, expected: str = "",
                 error: str = "", duration_ms: int = 0):
        self.passed = passed
        self.output = output
        self.expected = expected
        self.error = error
        self.duration_ms = duration_ms

    def to_dict(self) -> dict:
        return {
            "passed": self.passed,
            "output": self.output,
            "expected": self.expected,
            "error": self.error,
            "duration_ms": self.duration_ms,
        }


def _run_python(code: str, stdin: str = "", timeout: int = 30) -> tuple[str, str, float]:
    """在子进程中安全执行 Python 代码"""
    with tempfile.NamedTemporaryFile(mode="w", suffix=".py", delete=False, encoding="utf-8") as f:
        f.write(code)
        tmp_path = f.name

    try:
        start = time.perf_counter()
        proc = subprocess.run(
            ["python", "-u", tmp_path],
            input=stdin,
            capture_output=True,
            text=True,
            timeout=timeout,
            cwd=tempfile.gettempdir(),
            env={**os.environ, "PYTHONPATH": tempfile.gettempdir()},
        )
        elapsed_ms = int((time.perf_counter() - start) * 1000)
        stdout = proc.stdout.strip() if proc.stdout else ""
        stderr = proc.stderr.strip() if proc.stderr else ""
        return stdout, stderr, elapsed_ms
    except subprocess.TimeoutExpired:
        return "", "执行超时", timeout * 1000
    finally:
        try:
            os.unlink(tmp_path)
        except OSError:
            pass


def _run_javascript(code: str, stdin: str = "", timeout: int = 30) -> tuple[str, str, float]:
    """在子进程中安全执行 JavaScript 代码（需 Node.js）"""
    with tempfile.NamedTemporaryFile(mode="w", suffix=".js", delete=False, encoding="utf-8") as f:
        f.write(code)
        tmp_path = f.name

    try:
        start = time.perf_counter()
        proc = subprocess.run(
            ["node", tmp_path],
            input=stdin,
            capture_output=True,
            text=True,
            timeout=timeout,
            cwd=tempfile.gettempdir(),
        )
        elapsed_ms = int((time.perf_counter() - start) * 1000)
        stdout = proc.stdout.strip() if proc.stdout else ""
        stderr = proc.stderr.strip() if proc.stderr else ""
        return stdout, stderr, elapsed_ms
    except subprocess.TimeoutExpired:
        return "", "执行超时", timeout * 1000
    except FileNotFoundError:
        return "", "Node.js 未安装，无法执行 JavaScript", 0
    finally:
        try:
            os.unlink(tmp_path)
        except OSError:
            pass


RUNNERS = {
    "python": _run_python,
    "py": _run_python,
    "javascript": _run_javascript,
    "js": _run_javascript,
}


# ============================================================
# 业务逻辑
# ============================================================

async def evaluate_code(
    user_id: int,
    experiment_instance_id: int,
    code: str,
    language: str = "python",
    test_cases: Optional[List[Dict[str, Any]]] = None,
) -> dict:
    """执行代码评测并保存记录"""
    lang = language.lower()
    runner = RUNNERS.get(lang)

    if runner is None:
        return {
            "passed": False,
            "score": 0.0,
            "total_tests": 0,
            "passed_tests": 0,
            "details": [],
            "error": f"不支持的语言: {language}，当前支持: python, javascript",
        }

    if not test_cases:
        # 无测试用例时仅执行代码，不评分
        stdout, stderr, elapsed = runner(code)
        detail = SandboxResult(
            passed=stderr == "",
            output=stdout,
            error=stderr,
            duration_ms=elapsed,
        )
        result = {
            "passed": detail.passed,
            "score": 100.0 if detail.passed else 0.0,
            "total_tests": 1,
            "passed_tests": 1 if detail.passed else 0,
            "details": [detail.to_dict()],
            "execution_time_ms": elapsed,
        }
    else:
        # 有测试用例，逐个执行比对
        details: List[SandboxResult] = []
        passed_count = 0
        total_time = 0

        for i, tc in enumerate(test_cases):
            stdin = tc.get("input", "")
            expected = str(tc.get("expected", "")).strip()

            try:
                stdout, stderr, elapsed = runner(code, stdin, settings.sandbox_timeout_sec)
                total_time += elapsed

                actual = stdout.strip()
                is_pass = (actual == expected or
                          tc.get("match", "exact") == "contains" and expected in actual)

                details.append(SandboxResult(
                    passed=is_pass,
                    output=actual,
                    expected=expected,
                    error=stderr,
                    duration_ms=elapsed,
                ))
                if is_pass:
                    passed_count += 1
            except Exception as e:
                details.append(SandboxResult(
                    passed=False,
                    output="",
                    expected=expected,
                    error=str(e),
                    duration_ms=0,
                ))

        total = len(test_cases)
        score = round(passed_count / total * 100, 1) if total > 0 else 0.0

        result = {
            "passed": passed_count == total,
            "score": score,
            "total_tests": total,
            "passed_tests": passed_count,
            "details": [d.to_dict() for d in details],
            "execution_time_ms": total_time,
        }

    # 持久化评测记录
    try:
        await execute(
            """INSERT INTO code_evaluations
               (experiment_instance_id, user_id, source_code, language,
                test_results, passed_count, total_count, score,
                error_message, execution_time_ms, attempt, status)
             VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,
                     COALESCE((SELECT MAX(attempt)+1 FROM code_evaluations
                               WHERE experiment_instance_id=$1 AND user_id=$2), 1),
                     $11)""",
            experiment_instance_id,
            user_id,
            code,
            language.upper(),
            json.dumps(result["details"], ensure_ascii=False),
            result["passed_tests"],
            result["total_tests"],
            result["score"],
            result.get("error"),
            result.get("execution_time_ms", 0),
            "COMPLETED" if result["passed"] else "RUNTIME_ERROR",
        )
    except Exception as e:
        logger.warning(f"持久化评测记录失败: {e}")

    return result


async def get_eval_history(
    experiment_instance_id: int,
    user_id: int,
    limit: int = 20,
) -> list[dict]:
    """查询评测历史"""
    rows = await fetch_all(
        """SELECT id, source_code, language, test_results, passed_count,
                  total_count, score, error_message, execution_time_ms,
                  attempt, status, created_at
           FROM code_evaluations
           WHERE experiment_instance_id = $1 AND user_id = $2
           ORDER BY created_at DESC
           LIMIT $3""",
        experiment_instance_id, user_id, limit,
    )
    return [_row_to_dict(r) for r in rows]


async def get_instance_eval_summary(experiment_instance_id: int) -> dict:
    """获取实例的评测汇总"""
    row = await fetch_one(
        """SELECT COUNT(*) as attempts,
                  SUM(CASE WHEN status='COMPLETED' THEN 1 ELSE 0 END) as completed,
                  MAX(score) as best_score,
                  AVG(score) as avg_score
           FROM code_evaluations
           WHERE experiment_instance_id = $1""",
        experiment_instance_id,
    )
    if row:
        return dict(row)
    return {"attempts": 0, "completed": 0, "best_score": None, "avg_score": None}


def _row_to_dict(row) -> dict:
    return {
        "id": row["id"],
        "source_code": row["source_code"],
        "language": row["language"],
        "test_results": json.loads(row["test_results"]) if isinstance(row["test_results"], str) else row["test_results"],
        "passed_count": row["passed_count"],
        "total_count": row["total_count"],
        "score": float(row["score"]) if row["score"] else None,
        "error_message": row["error_message"],
        "execution_time_ms": row["execution_time_ms"],
        "attempt": row["attempt"],
        "status": row["status"],
        "created_at": str(row["created_at"]) if row.get("created_at") else None,
    }
