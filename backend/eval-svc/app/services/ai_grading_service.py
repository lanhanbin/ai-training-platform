"""AI 辅助批改 & 报告查重服务

AI 批改: 通过 httpx 调用 ai-svc，让 LLM 按多维度对报告/作业进行语义评分
报告查重: Jaccard 相似度 + 句粒度比对，识别抄袭嫌疑
"""

import json
import logging
import re
from typing import Optional, List, Dict, Any
from collections import Counter

import httpx

from app.db.database import fetch_one, fetch_all, execute, fetch_val
from app.core.config import settings

logger = logging.getLogger("eval-svc.grading")


# ============================================================
# AI 批改
# ============================================================

AI_GRADING_PROMPT = """你是一位严格的大学实验报告评审专家。请对以下实验报告按维度评分。

评分维度：
1. 完整性 (0-100): 报告结构是否完整，是否包含实验目的、方法、结果、讨论
2. 准确性 (0-100): 实验数据和分析是否准确，结论是否合理
3. 深度 (0-100): 分析是否有深度，是否有批判性思考和扩展讨论
4. 结构 (0-100): 格式排版、图表质量、语言表达

请以 JSON 格式返回评分结果（不要包含其他文字）:
{
  "total_score": 0,
  "dimensions": [
    {"dim": "完整性", "score": 0, "comment": ""},
    {"dim": "准确性", "score": 0, "comment": ""},
    {"dim": "深度", "score": 0, "comment": ""},
    {"dim": "结构", "score": 0, "comment": ""}
  ],
  "overall_comment": ""
}"""


async def _call_ai_for_grading(content: str, report_title: str = "") -> dict:
    """调用 ai-svc 进行 AI 批改"""
    messages = [
        {"role": "system", "content": AI_GRADING_PROMPT},
        {"role": "user", "content": f"实验报告标题: {report_title}\n\n报告内容:\n{content[:8000]}"},
    ]

    async with httpx.AsyncClient(timeout=120.0) as client:
        try:
            resp = await client.post(
                f"{settings.ai_svc_url}/api/ai/chat",
                json={
                    "model": "default",
                    "messages": messages,
                    "temperature": 0.3,
                    "max_tokens": 4096,
                },
                headers={"X-User-Id": "0"},
            )
            resp.raise_for_status()
            data = resp.json()

            # 提取 AI 返回的文本
            ai_text = ""
            if "choices" in data and len(data.get("choices", [])) > 0:
                ai_text = data["choices"][0].get("message", {}).get("content", "")
            elif "content" in data:
                ai_text = data["content"]
            elif "data" in data and "content" in data["data"]:
                ai_text = data["data"]["content"]
            else:
                ai_text = str(data)

            # 尝试从 AI 回复中提取 JSON
            return _extract_grading_json(ai_text, ai_text)

        except httpx.TimeoutException:
            logger.error("AI 批改请求超时")
            return _fallback_grading(content)
        except Exception as e:
            logger.error(f"AI 批改请求失败: {e}")
            return _fallback_grading(content)


def _extract_grading_json(ai_text: str, raw_response: str) -> dict:
    """从 AI 返回文本中提取 JSON 评分结果"""
    # 尝试匹配 JSON 块
    json_match = re.search(r'\{[^{}]*"total_score"[^{}]*\}', ai_text, re.DOTALL)
    if json_match:
        try:
            parsed = json.loads(json_match.group())
            parsed["ai_raw_response"] = raw_response
            return parsed
        except json.JSONDecodeError:
            pass

    # 尝试匹配更宽松的 JSON
    json_match = re.search(r'\{[\s\S]*\}', ai_text)
    if json_match:
        try:
            parsed = json.loads(json_match.group())
            parsed["ai_raw_response"] = raw_response
            return parsed
        except json.JSONDecodeError:
            pass

    # Fallback: 基于长度和关键词的粗略评分
    return _fallback_grading(raw_response)


def _fallback_grading(content: str) -> dict:
    """Fallback 评分：基于报告长度和关键词的简单评分"""
    score = min(85, max(40, len(content) // 50))
    return {
        "total_score": score,
        "dimensions": [
            {"dim": "完整性", "score": score, "comment": "自动评分（AI服务暂时不可用）"},
            {"dim": "准确性", "score": score, "comment": "自动评分"},
            {"dim": "深度", "score": score, "comment": "自动评分"},
            {"dim": "结构", "score": score, "comment": "自动评分"},
        ],
        "overall_comment": "AI 评分服务暂时不可用，此为自动生成的参考评分。",
        "confidence": 0.1,
    }


async def grade_by_ai(
    user_id: int,
    target_type: str,
    target_id: int,
    content: str,
    title: str = "",
) -> dict:
    """AI 辅助批改主入口"""
    # 调用 AI
    grading = await _call_ai_for_grading(content, title)

    total_score = grading.get("total_score", 0)
    dimensions = grading.get("dimensions", [])
    confidence = grading.get("confidence", 0.5)
    overall_comment = grading.get("overall_comment", "")
    raw_response = grading.get("ai_raw_response", "")

    # 持久化
    try:
        await execute(
            """INSERT INTO ai_grading_records
               (target_type, target_id, user_id, total_score, dimension_scores,
                ai_comment, ai_raw_response, confidence, status)
             VALUES ($1,$2,$3,$4,$5,$6,$7,$8,'COMPLETED')""",
            target_type,
            target_id,
            user_id,
            total_score,
            json.dumps(dimensions, ensure_ascii=False),
            overall_comment,
            raw_response[:8000],
            confidence,
        )
    except Exception as e:
        logger.warning(f"持久化 AI 批改记录失败: {e}")

    return {
        "target_type": target_type,
        "target_id": target_id,
        "score": total_score,
        "dimensions": dimensions,
        "feedback": overall_comment,
        "confidence": confidence,
        "ai_graded": True,
    }


async def human_adjust_grading(
    grading_id: int,
    human_score: float,
    human_comment: str,
    grader_id: int,
) -> dict:
    """人工调整 AI 评分"""
    row = await fetch_one(
        "SELECT * FROM ai_grading_records WHERE id = $1", grading_id
    )
    if not row:
        raise ValueError(f"批改记录不存在: {grading_id}")

    await execute(
        """UPDATE ai_grading_records
           SET human_adjusted = TRUE, human_score = $2,
               human_comment = $3, graded_by = $4
           WHERE id = $1""",
        grading_id, human_score, human_comment, grader_id,
    )
    return {"id": grading_id, "adjusted": True, "human_score": human_score}


async def get_grading_record(
    target_type: str,
    target_id: int,
    user_id: int,
) -> Optional[dict]:
    """查询某目标的最新 AI 批改记录"""
    row = await fetch_one(
        """SELECT * FROM ai_grading_records
           WHERE target_type=$1 AND target_id=$2 AND user_id=$3
           ORDER BY created_at DESC LIMIT 1""",
        target_type, target_id, user_id,
    )
    if not row:
        return None
    return {
        "id": row["id"],
        "target_type": row["target_type"],
        "target_id": row["target_id"],
        "total_score": float(row["total_score"]) if row["total_score"] else None,
        "dimension_scores": json.loads(row["dimension_scores"]) if isinstance(row["dimension_scores"], str) else row["dimension_scores"],
        "ai_comment": row["ai_comment"],
        "confidence": float(row["confidence"]) if row["confidence"] else None,
        "human_adjusted": row["human_adjusted"],
        "human_score": float(row["human_score"]) if row["human_score"] else None,
        "human_comment": row["human_comment"],
        "created_at": str(row["created_at"]),
    }


# ============================================================
# 报告查重
# ============================================================

def _tokenize(text: str) -> list[str]:
    """中文分句/分词（简易实现）"""
    sentences = re.split(r'[。！？\n;；.!?\s]+', text)
    return [s.strip() for s in sentences if len(s.strip()) > 5]


def _jaccard_similarity(a: list[str], b: list[str]) -> float:
    """计算 Jaccard 相似度"""
    set_a, set_b = set(a), set(b)
    if not set_a and not set_b:
        return 0.0
    intersection = len(set_a & set_b)
    union = len(set_a | set_b)
    return intersection / union if union > 0 else 0.0


def _find_overlap_chunks(a: list[str], b: list[str], threshold: float = 1.0) -> list:
    """找出完全相同的句子"""
    set_b = set(b)
    return [s for s in a if s in set_b]


async def check_report_similarity(report_id: int) -> dict:
    """检查某份报告与其他所有报告的相似度"""
    # 获取目标报告内容
    target = await fetch_one(
        "SELECT id, content, user_id FROM experiment_reports WHERE id = $1",
        report_id,
    )
    if not target:
        raise ValueError(f"报告不存在: {report_id}")

    target_content = target["content"] or ""
    target_tokens = _tokenize(target_content)
    if not target_tokens:
        return {"report_id": report_id, "similar_reports": [], "total_checked": 0}

    # 获取所有其他报告
    others = await fetch_all(
        "SELECT id, content, user_id FROM experiment_reports WHERE id != $1",
        report_id,
    )

    results = []
    for other in others:
        other_content = other["content"] or ""
        other_tokens = _tokenize(other_content)
        sim = _jaccard_similarity(target_tokens, other_tokens) * 100
        overlap = _find_overlap_chunks(target_tokens, other_tokens)

        if sim > 10:
            results.append({
                "report_id": other["id"],
                "user_id": other["user_id"],
                "similarity": round(sim, 2),
                "overlap_count": len(overlap),
                "is_plagiarism": sim >= settings.plagiarism_threshold * 100,
            })

        # 持久化
        try:
            await execute(
                """INSERT INTO report_similarity (report_a_id, report_b_id, similarity, overlap_chunks)
                   VALUES ($1,$2,$3,$4)
                   ON CONFLICT (report_a_id, report_b_id) DO UPDATE
                   SET similarity=$3, overlap_chunks=$4, checked_at=CURRENT_TIMESTAMP""",
                min(report_id, other["id"]),
                max(report_id, other["id"]),
                round(sim, 2),
                json.dumps(overlap[:20], ensure_ascii=False),  # 最多存20个重叠句
            )
        except Exception:
            pass

    results.sort(key=lambda x: x["similarity"], reverse=True)
    plagiarism_count = sum(1 for r in results if r["is_plagiarism"])

    return {
        "report_id": report_id,
        "similar_reports": results[:20],
        "plagiarism_count": plagiarism_count,
        "total_checked": len(results),
    }


async def get_similarity_pair(report_a_id: int, report_b_id: int) -> Optional[dict]:
    """查询两份报告之间的相似度"""
    row = await fetch_one(
        """SELECT * FROM report_similarity
           WHERE (report_a_id=$1 AND report_b_id=$2)
              OR (report_a_id=$2 AND report_b_id=$1)""",
        report_a_id, report_b_id,
    )
    if not row:
        return None
    return {
        "report_a_id": row["report_a_id"],
        "report_b_id": row["report_b_id"],
        "similarity": float(row["similarity"]),
        "overlap_chunks": json.loads(row["overlap_chunks"]) if isinstance(row["overlap_chunks"], str) else row["overlap_chunks"],
        "checked_at": str(row["checked_at"]),
    }
