"""成绩统计服务 — 成绩录入、总评计算、排名、等级评定"""

import logging
from typing import Optional, List, Dict, Any
from datetime import datetime, date

from app.db.database import fetch_one, fetch_all, execute, fetch_val

logger = logging.getLogger("eval-svc.grade")


# ============================================================
# 成绩录入
# ============================================================

async def record_grade(
    user_id: int,
    course_id: int,
    category: str,
    source_id: int,
    score: float,
    max_score: float = 100.0,
    weight: float = 100.0,
    class_id: Optional[int] = None,
    semester_id: Optional[int] = None,
    source_title: str = "",
    comment: str = "",
    ai_graded: bool = False,
    graded_by: Optional[int] = None,
) -> dict:
    """录入/更新单条成绩"""
    await execute(
        """INSERT INTO grade_records
           (user_id, course_id, class_id, semester_id, category, source_id,
            source_title, score, max_score, weight, ai_graded, graded_by,
            graded_at, comment)
         VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,CURRENT_TIMESTAMP,$13)
         ON CONFLICT (user_id, source_id, category) DO UPDATE
         SET score=$8, max_score=$9, weight=$10,
             ai_graded=$11, graded_by=$12, graded_at=CURRENT_TIMESTAMP, comment=$13""",
        user_id, course_id, class_id, semester_id, category, source_id,
        source_title, score, max_score, weight, ai_graded, graded_by, comment,
    )
    return {
        "user_id": user_id,
        "course_id": course_id,
        "category": category,
        "source_id": source_id,
        "score": score,
        "recorded": True,
    }


async def batch_record_grades(grades: List[dict]) -> dict:
    """批量录入成绩"""
    success = 0
    failed = 0
    for g in grades:
        try:
            await record_grade(**g)
            success += 1
        except Exception as e:
            logger.error(f"录入成绩失败 (user={g.get('user_id')}, src={g.get('source_id')}): {e}")
            failed += 1
    return {"success": success, "failed": failed, "total": len(grades)}


# ============================================================
# 成绩查询
# ============================================================

async def get_user_grades(
    user_id: int,
    course_id: Optional[int] = None,
    class_id: Optional[int] = None,
    category: Optional[str] = None,
) -> list[dict]:
    """查询用户成绩列表"""
    conditions = ["user_id = $1"]
    params: list = [user_id]
    idx = 2

    if course_id:
        conditions.append(f"course_id = ${idx}")
        params.append(course_id)
        idx += 1
    if class_id:
        conditions.append(f"class_id = ${idx}")
        params.append(class_id)
        idx += 1
    if category:
        conditions.append(f"category = ${idx}")
        params.append(category)
        idx += 1

    query = f"""SELECT * FROM grade_records
               WHERE {' AND '.join(conditions)}
               ORDER BY created_at DESC"""

    rows = await fetch_all(query, *params)
    return [_grade_row(r) for r in rows]


async def get_course_grades(
    course_id: int,
    class_id: Optional[int] = None,
    category: Optional[str] = None,
) -> list[dict]:
    """查询课程成绩列表（教师视图）"""
    conditions = ["course_id = $1"]
    params: list = [course_id]
    idx = 2

    if class_id:
        conditions.append(f"class_id = ${idx}")
        params.append(class_id)
        idx += 1
    if category:
        conditions.append(f"category = ${idx}")
        params.append(category)
        idx += 1

    rows = await fetch_all(
        f"""SELECT gr.*, u.real_name as student_name
            FROM grade_records gr
            LEFT JOIN users u ON gr.user_id = u.id
            WHERE {' AND '.join(conditions)}
            ORDER BY gr.user_id, gr.created_at DESC""",
        *params,
    )
    return [_grade_row(r) for r in rows]


async def get_grade_summary(course_id: int, class_id: Optional[int] = None) -> dict:
    """课程成绩摘要统计"""
    extra = "AND class_id = $2" if class_id else ""
    params = [course_id]
    if class_id:
        params.append(class_id)

    stats = await fetch_one(
        f"""SELECT
              COUNT(DISTINCT user_id) as student_count,
              ROUND(AVG(score)::numeric, 2) as mean,
              ROUND(PERCENTILE_CONT(0.5) WITHIN GROUP (ORDER BY score)::numeric, 2) as median,
              ROUND(CAST(SUM(CASE WHEN score >= 60 THEN 1 ELSE 0 END) AS numeric) /
                   NULLIF(COUNT(DISTINCT user_id), 0) * 100, 1) as pass_rate
           FROM grade_records
           WHERE course_id = $1 {extra}""",
        *params,
    )

    # 分数分布
    dist_rows = await fetch_all(
        f"""SELECT
              CASE
                WHEN score >= 90 THEN '90-100'
                WHEN score >= 80 THEN '80-89'
                WHEN score >= 70 THEN '70-79'
                WHEN score >= 60 THEN '60-69'
                ELSE '<60'
              END as range_,
              COUNT(DISTINCT user_id) as count
           FROM grade_records
           WHERE course_id = $1 {extra}
           GROUP BY range_
           ORDER BY range_ DESC""",
        *params,
    )

    distribution = {r["range_"]: r["count"] for r in dist_rows}

    return {
        "student_count": stats["student_count"] if stats else 0,
        "mean": float(stats["mean"]) if stats and stats["mean"] else 0,
        "median": float(stats["median"]) if stats and stats["median"] else 0,
        "pass_rate": float(stats["pass_rate"]) if stats and stats["pass_rate"] else 0,
        "distribution": distribution,
    }


# ============================================================
# 总评计算
# ============================================================

def _grade_letter(score: float) -> str:
    """分数转等级"""
    if score >= 95:
        return "A+"
    elif score >= 90:
        return "A"
    elif score >= 85:
        return "B+"
    elif score >= 80:
        return "B"
    elif score >= 70:
        return "C"
    elif score >= 60:
        return "D"
    else:
        return "F"


async def calculate_final_grade(
    user_id: int,
    course_id: int,
    class_id: Optional[int] = None,
) -> dict:
    """计算课程总评 — 按加权公式汇总各项成绩"""
    grades = await fetch_all(
        """SELECT category, score, weight, max_score
           FROM grade_records
           WHERE user_id=$1 AND course_id=$2""",
        user_id, course_id,
    )

    if not grades:
        return {
            "user_id": user_id,
            "course_id": course_id,
            "total_score": None,
            "grade_letter": "N/A",
            "detail": {"error": "无成绩记录"},
        }

    # 按类别加权平均
    total_weighted = 0.0
    total_weight = 0.0
    category_scores: Dict[str, list] = {}

    for g in grades:
        cat = g["category"]
        score = float(g["score"])
        weight = float(g.get("weight", 100))
        max_s = float(g.get("max_score", 100))

        # 归一化到百分制
        normalized = (score / max_s * 100) if max_s > 0 else score
        total_weighted += normalized * weight
        total_weight += weight

        if cat not in category_scores:
            category_scores[cat] = []
        category_scores[cat].append(normalized)

    final_score = round(total_weighted / total_weight, 2) if total_weight > 0 else 0.0

    # 各类别平均分
    experiment_avg = round(sum(category_scores.get("EXPERIMENT", [0])) / max(1, len(category_scores.get("EXPERIMENT", [0]))), 2)
    assignment_avg = round(sum(category_scores.get("ASSIGNMENT", [0])) / max(1, len(category_scores.get("ASSIGNMENT", [0]))), 2)
    exam_score = round(sum(category_scores.get("EXAM", [0])) / max(1, len(category_scores.get("EXAM", [0]))), 2) if category_scores.get("EXAM") else None

    # 班级排名
    rank, total_students = None, 0
    try:
        rank_row = await fetch_one(
            """SELECT COUNT(*)+1 as rank
               FROM course_final_grades
               WHERE course_id=$1 AND total_score > $2""",
            course_id, final_score,
        )
        total_row = await fetch_one(
            "SELECT COUNT(*) as total FROM course_final_grades WHERE course_id=$1",
            course_id,
        )
        rank = rank_row["rank"] if rank_row else None
        total_students = total_row["total"] if total_row else 0
    except Exception:
        pass

    letter = _grade_letter(final_score)

    # 持久化总评
    try:
        await execute(
            """INSERT INTO course_final_grades
               (user_id, course_id, class_id, total_score, grade_letter,
                rank_in_class, total_students, experiment_avg, assignment_avg, exam_score)
             VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10)
             ON CONFLICT (user_id, course_id, class_id) DO UPDATE
             SET total_score=$4, grade_letter=$5, rank_in_class=$6,
                 total_students=$7, experiment_avg=$8, assignment_avg=$9,
                 exam_score=$10, calculated_at=CURRENT_TIMESTAMP""",
            user_id, course_id, class_id, final_score, letter,
            rank, total_students, experiment_avg, assignment_avg, exam_score,
        )
    except Exception as e:
        logger.warning(f"持久化总评失败: {e}")

    return {
        "user_id": user_id,
        "course_id": course_id,
        "total_score": final_score,
        "grade_letter": letter,
        "rank_in_class": rank,
        "total_students": total_students,
        "experiment_avg": experiment_avg,
        "assignment_avg": assignment_avg,
        "exam_score": exam_score,
    }


async def get_course_final_grades(
    course_id: int,
    class_id: Optional[int] = None,
) -> list[dict]:
    """查询课程所有学生的总评"""
    conditions = ["cfg.course_id = $1"]
    params: list = [course_id]
    idx = 2

    if class_id:
        conditions.append(f"cfg.class_id = ${idx}")
        params.append(class_id)
        idx += 1

    rows = await fetch_all(
        f"""SELECT cfg.*, u.real_name as student_name, u.username
            FROM course_final_grades cfg
            LEFT JOIN users u ON cfg.user_id = u.id
            WHERE {' AND '.join(conditions)}
            ORDER BY cfg.total_score DESC""",
        *params,
    )
    return [_final_grade_row(r) for r in rows]


def _grade_row(r) -> dict:
    return {
        "id": r["id"],
        "user_id": r["user_id"],
        "course_id": r["course_id"],
        "class_id": r.get("class_id"),
        "category": r["category"],
        "source_id": r["source_id"],
        "source_title": r.get("source_title", ""),
        "score": float(r["score"]),
        "max_score": float(r["max_score"]),
        "weight": float(r.get("weight", 100)),
        "ai_graded": r.get("ai_graded", False),
        "comment": r.get("comment", ""),
        "student_name": r.get("student_name", ""),
        "graded_at": str(r["graded_at"]) if r.get("graded_at") else None,
    }


def _final_grade_row(r) -> dict:
    return {
        "user_id": r["user_id"],
        "course_id": r["course_id"],
        "total_score": float(r["total_score"]) if r["total_score"] else None,
        "grade_letter": r["grade_letter"],
        "rank_in_class": r["rank_in_class"],
        "total_students": r["total_students"],
        "experiment_avg": float(r["experiment_avg"]) if r["experiment_avg"] else None,
        "assignment_avg": float(r["assignment_avg"]) if r["assignment_avg"] else None,
        "exam_score": float(r["exam_score"]) if r["exam_score"] else None,
        "student_name": r.get("student_name", ""),
        "username": r.get("username", ""),
        "calculated_at": str(r["calculated_at"]) if r.get("calculated_at") else None,
    }
