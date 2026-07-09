"""学情分析服务 — 知识点掌握度、学习行为、学困生预警"""

import json
import logging
from typing import Optional, List
from datetime import datetime, timedelta, date

from app.db.database import fetch_one, fetch_all, execute, fetch_val

logger = logging.getLogger("eval-svc.analytics")


# ============================================================
# 知识点掌握度
# ============================================================

async def get_knowledge_mastery(
    user_id: int,
    course_id: Optional[int] = None,
) -> list[dict]:
    """获取学生知识点掌握度"""
    if course_id:
        rows = await fetch_all(
            """SELECT km.*, kp.title as kp_name, kp.section_id
               FROM knowledge_mastery km
               JOIN knowledge_points kp ON km.kp_id = kp.id
               WHERE km.user_id = $1 AND kp.course_id = $2
               ORDER BY km.mastery_level ASC""",
            user_id, course_id,
        )
    else:
        rows = await fetch_all(
            """SELECT km.*, kp.title as kp_name, kp.section_id
               FROM knowledge_mastery km
               JOIN knowledge_points kp ON km.kp_id = kp.id
               WHERE km.user_id = $1
               ORDER BY km.mastery_level ASC""",
            user_id,
        )

    return [
        {
            "kp_id": r["kp_id"],
            "kp_name": r.get("kp_name", ""),
            "mastery_level": float(r["mastery_level"]),
            "data_sources": json.loads(r["data_sources"]) if isinstance(r["data_sources"], str) else r["data_sources"],
            "last_updated": str(r["last_updated"]),
        }
        for r in rows
    ]


async def update_knowledge_mastery(
    user_id: int,
    kp_id: int,
    source_type: str,
    score: float,
) -> dict:
    """更新知识点掌握度"""
    source_entry = {"type": source_type, "score": score, "updated_at": datetime.now().isoformat()}

    existing = await fetch_one(
        "SELECT * FROM knowledge_mastery WHERE user_id=$1 AND kp_id=$2",
        user_id, kp_id,
    )

    if existing:
        sources = json.loads(existing["data_sources"]) if isinstance(existing["data_sources"], str) else existing["data_sources"] or []
        sources.append(source_entry)

        # 加权平均：新来源权重 0.3, 历史权重 0.7
        old_level = float(existing["mastery_level"])
        new_level = round(old_level * 0.7 + score * 0.3, 2)

        await execute(
            """UPDATE knowledge_mastery
               SET mastery_level=$3, data_sources=$4, last_updated=CURRENT_TIMESTAMP
               WHERE user_id=$1 AND kp_id=$2""",
            user_id, kp_id, new_level, json.dumps(sources, ensure_ascii=False),
        )
        return {"kp_id": kp_id, "mastery_level": new_level, "updated": True}
    else:
        await execute(
            """INSERT INTO knowledge_mastery (user_id, kp_id, mastery_level, data_sources)
               VALUES ($1,$2,$3,$4)""",
            user_id, kp_id, score, json.dumps([source_entry], ensure_ascii=False),
        )
        return {"kp_id": kp_id, "mastery_level": score, "updated": True}


async def get_course_kp_mastery_summary(course_id: int) -> dict:
    """课程知识点掌握度概览（所有学生平均）"""
    rows = await fetch_all(
        """SELECT kp.id as kp_id, kp.title as kp_name,
                  ROUND(AVG(km.mastery_level)::numeric, 2) as avg_mastery,
                  COUNT(DISTINCT km.user_id) as student_count
           FROM knowledge_points kp
           LEFT JOIN knowledge_mastery km ON kp.id = km.kp_id
           WHERE kp.course_id = $1
           GROUP BY kp.id, kp.title
           ORDER BY avg_mastery ASC""",
        course_id,
    )

    items = [
        {
            "kp_id": r["kp_id"],
            "kp_name": r["kp_name"],
            "avg_mastery": float(r["avg_mastery"]) if r["avg_mastery"] else 0,
            "student_count": r["student_count"],
        }
        for r in rows
    ]

    return {
        "course_id": course_id,
        "knowledge_points": items,
        "weak_topics": [i for i in items if i["avg_mastery"] < 60][:5],
        "strong_topics": [i for i in items if i["avg_mastery"] >= 80][:5],
    }


# ============================================================
# 学习行为分析
# ============================================================

async def get_learning_behavior(
    user_id: int,
    course_id: Optional[int] = None,
    days: int = 30,
) -> dict:
    """获取学生学习行为分析"""
    since = date.today() - timedelta(days=days)

    conditions = ["user_id = $1", "stat_date >= $2"]
    params: list = [user_id, since]
    idx = 3

    if course_id:
        conditions.append(f"course_id = ${idx}")
        params.append(course_id)
        idx += 1

    rows = await fetch_all(
        f"""SELECT * FROM learning_behaviors
            WHERE {' AND '.join(conditions)}
            ORDER BY stat_date ASC""",
        *params,
    )

    if not rows:
        return {
            "user_id": user_id,
            "days_tracked": 0,
            "summary": {"total_online_hours": 0, "total_interactions": 0, "total_experiments": 0, "total_questions": 0},
            "daily": [],
        }

    total_online = sum(r["online_minutes"] for r in rows) / 60
    total_interactions = sum(r["active_interactions"] for r in rows)
    total_experiments = sum(r["experiments_completed"] for r in rows)
    total_questions = sum(r["questions_asked"] for r in rows)

    daily = [
        {
            "date": str(r["stat_date"]),
            "online_minutes": r["online_minutes"],
            "interactions": r["active_interactions"],
            "questions": r["questions_asked"],
            "experiments": r["experiments_completed"],
            "logins": r["login_count"],
        }
        for r in rows
    ]

    return {
        "user_id": user_id,
        "days_tracked": len(rows),
        "summary": {
            "total_online_hours": round(total_online, 1),
            "total_interactions": total_interactions,
            "total_experiments": total_experiments,
            "total_questions": total_questions,
            "avg_daily_minutes": round(total_online * 60 / max(1, len(rows)), 0),
            "experiment_completion_rate": f"{min(100, total_experiments)}",
        },
        "daily": daily,
    }


async def record_behavior(
    user_id: int,
    course_id: int,
    online_minutes: int = 0,
    interactions: int = 0,
    questions: int = 0,
    experiments: int = 0,
    logins: int = 0,
) -> dict:
    """记录学习行为（Upsert 当日数据）"""
    today = date.today()

    await execute(
        """INSERT INTO learning_behaviors
           (user_id, course_id, stat_date, online_minutes, active_interactions,
            questions_asked, experiments_completed, login_count)
         VALUES ($1,$2,$3,$4,$5,$6,$7,$8)
         ON CONFLICT (user_id, course_id, stat_date) DO UPDATE
         SET online_minutes = learning_behaviors.online_minutes + $4,
             active_interactions = learning_behaviors.active_interactions + $5,
             questions_asked = learning_behaviors.questions_asked + $6,
             experiments_completed = learning_behaviors.experiments_completed + $7,
             login_count = learning_behaviors.login_count + $8""",
        user_id, course_id, today,
        online_minutes, interactions, questions, experiments, logins,
    )
    return {"user_id": user_id, "course_id": course_id, "date": str(today), "recorded": True}


async def get_course_behavior_summary(course_id: int, days: int = 7) -> dict:
    """课程行为摘要（教师视角）"""
    since = date.today() - timedelta(days=days)

    row = await fetch_one(
        """SELECT COUNT(DISTINCT user_id) as active_students,
                  ROUND(AVG(online_minutes)::numeric, 1) as avg_online_minutes,
                  SUM(active_interactions) as total_interactions,
                  SUM(experiments_completed) as total_experiments,
                  SUM(questions_asked) as total_questions
           FROM learning_behaviors
           WHERE course_id=$1 AND stat_date >= $2""",
        course_id, since,
    )

    if not row:
        return {"course_id": course_id, "active_students": 0}

    return {
        "course_id": course_id,
        "days": days,
        "active_students": row["active_students"] or 0,
        "avg_online_minutes": float(row["avg_online_minutes"]) if row["avg_online_minutes"] else 0,
        "total_interactions": row["total_interactions"] or 0,
        "total_experiments": row["total_experiments"] or 0,
        "total_questions": row["total_questions"] or 0,
    }


# ============================================================
# 学困生预警
# ============================================================

async def generate_alerts(course_id: int) -> dict:
    """自动检测并生成学困生预警"""
    alerts_created = 0

    # 1. 成绩过低预警
    scores = await fetch_all(
        """SELECT cfg.user_id, cfg.total_score
           FROM course_final_grades cfg
           WHERE cfg.course_id=$1 AND cfg.total_score < 60""",
        course_id,
    )
    for s in scores:
        try:
            await execute(
                """INSERT INTO learning_alerts
                   (user_id, course_id, alert_type, alert_level, alert_detail)
                 VALUES ($1,$2,'LOW_SCORE','WARNING',$3)""",
                s["user_id"], course_id,
                json.dumps({"total_score": float(s["total_score"])}, ensure_ascii=False),
            )
            alerts_created += 1
        except Exception:
            pass

    # 2. 不活跃预警（近 7 天无学习记录）
    since = date.today() - timedelta(days=7)
    inactive = await fetch_all(
        """SELECT DISTINCT cs.user_id
           FROM class_students cs
           JOIN classes c ON cs.class_id = c.id
           WHERE c.course_id = $1
           AND cs.user_id NOT IN (
               SELECT DISTINCT user_id FROM learning_behaviors
               WHERE course_id=$1 AND stat_date >= $2
           )""",
        course_id, since,
    )
    for u in inactive:
        try:
            await execute(
                """INSERT INTO learning_alerts
                   (user_id, course_id, alert_type, alert_level, alert_detail)
                 VALUES ($1,$2,'INACTIVE','WARNING',$3)""",
                u["user_id"], course_id,
                json.dumps({"last_active_days_ago": ">7"}, ensure_ascii=False),
            )
            alerts_created += 1
        except Exception:
            pass

    return {"course_id": course_id, "alerts_created": alerts_created}


async def get_alerts(
    course_id: Optional[int] = None,
    alert_level: Optional[str] = None,
    resolved: Optional[bool] = None,
    limit: int = 50,
) -> list[dict]:
    """查询预警列表"""
    conditions = []
    params = []
    idx = 1

    if course_id:
        conditions.append(f"la.course_id = ${idx}")
        params.append(course_id)
        idx += 1
    if alert_level:
        conditions.append(f"la.alert_level = ${idx}")
        params.append(alert_level)
        idx += 1
    if resolved is not None:
        conditions.append(f"la.is_resolved = ${idx}")
        params.append(resolved)
        idx += 1

    where = " AND ".join(conditions) if conditions else "1=1"

    rows = await fetch_all(
        f"""SELECT la.*, u.real_name as student_name, u.username
            FROM learning_alerts la
            LEFT JOIN users u ON la.user_id = u.id
            WHERE {where}
            ORDER BY la.created_at DESC
            LIMIT {limit}""",
        *params,
    )

    return [
        {
            "id": r["id"],
            "user_id": r["user_id"],
            "course_id": r["course_id"],
            "alert_type": r["alert_type"],
            "alert_level": r["alert_level"],
            "alert_detail": json.loads(r["alert_detail"]) if isinstance(r["alert_detail"], str) else r["alert_detail"],
            "is_resolved": r["is_resolved"],
            "student_name": r.get("student_name", ""),
            "username": r.get("username", ""),
            "created_at": str(r["created_at"]),
        }
        for r in rows
    ]


async def resolve_alert(alert_id: int, resolved_by: int) -> dict:
    """处理/关闭预警"""
    row = await fetch_one("SELECT * FROM learning_alerts WHERE id=$1", alert_id)
    if not row:
        raise ValueError(f"预警不存在: {alert_id}")

    await execute(
        """UPDATE learning_alerts
           SET is_resolved=TRUE, resolved_by=$2, resolved_at=CURRENT_TIMESTAMP
           WHERE id=$1""",
        alert_id, resolved_by,
    )
    return {"id": alert_id, "resolved": True}


async def get_student_risk_summary(user_id: int, course_id: int) -> dict:
    """学生风险画像"""
    # 未解决预警数
    alert_count = await fetch_val(
        """SELECT COUNT(*) FROM learning_alerts
           WHERE user_id=$1 AND course_id=$2 AND is_resolved=FALSE""",
        user_id, course_id,
    )

    # 成绩趋势
    grades = await fetch_all(
        """SELECT score, created_at FROM grade_records
           WHERE user_id=$1 AND course_id=$2
           ORDER BY created_at DESC LIMIT 10""",
        user_id, course_id,
    )

    recent_scores = [float(g["score"]) for g in grades]

    # 行为数据
    behavior = await get_learning_behavior(user_id, course_id, days=14)

    risk_level = "low"
    if alert_count and alert_count >= 3:
        risk_level = "critical"
    elif alert_count and alert_count >= 1:
        risk_level = "warning"
    elif recent_scores and sum(recent_scores) / len(recent_scores) < 60:
        risk_level = "warning"

    return {
        "user_id": user_id,
        "course_id": course_id,
        "risk_level": risk_level,
        "open_alerts": alert_count or 0,
        "recent_scores": recent_scores[:5],
        "avg_recent_score": round(sum(recent_scores) / len(recent_scores), 2) if recent_scores else None,
        "behavior_summary": behavior.get("summary", {}),
    }
