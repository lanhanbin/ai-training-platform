"""Excel 成绩导出服务 — 使用 openpyxl 生成规范化成绩表"""

import logging
import io
from datetime import datetime
from typing import Optional

from openpyxl import Workbook
from openpyxl.styles import Font, Alignment, Border, Side, PatternFill
from openpyxl.utils import get_column_letter

from app.db.database import execute, fetch_all

logger = logging.getLogger("eval-svc.export")

# 样式常量
HEADER_FONT = Font(name="微软雅黑", bold=True, size=12, color="FFFFFF")
HEADER_FILL = PatternFill(start_color="4472C4", end_color="4472C4", fill_type="solid")
HEADER_ALIGNMENT = Alignment(horizontal="center", vertical="center")
CELL_ALIGNMENT = Alignment(horizontal="center", vertical="center", wrap_text=True)
THIN_BORDER = Border(
    left=Side(style="thin"),
    right=Side(style="thin"),
    top=Side(style="thin"),
    bottom=Side(style="thin"),
)
TITLE_FONT = Font(name="微软雅黑", bold=True, size=16)


async def export_grades_to_bytes(
    course_id: int,
    class_id: Optional[int] = None,
    export_type: str = "COURSE",
    exported_by: Optional[int] = None,
) -> bytes:
    """导出成绩为 Excel 文件（bytes）"""
    wb = Workbook()
    ws = wb.active
    ws.title = "成绩总表"

    # === 标题行 ===
    ws.merge_cells("A1:J1")
    title_cell = ws["A1"]
    title_cell.value = "课程成绩总表"
    title_cell.font = TITLE_FONT
    title_cell.alignment = Alignment(horizontal="center", vertical="center")

    # 生成时间
    ws.merge_cells("A2:J2")
    info_cell = ws["A2"]
    info_cell.value = f"导出时间: {datetime.now().strftime('%Y-%m-%d %H:%M:%S')}"
    info_cell.font = Font(name="微软雅黑", size=10, color="888888")
    info_cell.alignment = Alignment(horizontal="center")

    # === 表头 ===
    headers = [
        "序号", "学号", "姓名",
        "实验平均", "作业平均", "考试分数",
        "总评成绩", "等级", "班级排名", "更新时间",
    ]
    for col, header in enumerate(headers, 1):
        cell = ws.cell(row=4, column=col, value=header)
        cell.font = HEADER_FONT
        cell.fill = HEADER_FILL
        cell.alignment = HEADER_ALIGNMENT
        cell.border = THIN_BORDER

    # === 数据行 ===
    conditions = ["cfg.course_id = $1"]
    params: list = [course_id]
    idx = 2

    if class_id:
        conditions.append(f"cfg.class_id = ${idx}")
        params.append(class_id)
        idx += 1

    rows = await fetch_all(
        f"""SELECT u.username, u.real_name, cfg.total_score, cfg.grade_letter,
                   cfg.rank_in_class, cfg.total_students, cfg.experiment_avg,
                   cfg.assignment_avg, cfg.exam_score, cfg.calculated_at
            FROM course_final_grades cfg
            LEFT JOIN users u ON cfg.user_id = u.id
            WHERE {' AND '.join(conditions)}
            ORDER BY cfg.total_score DESC""",
        *params,
    )

    row_num = 5
    for i, r in enumerate(rows, 1):
        values = [
            i,
            r.get("username", ""),
            r.get("real_name", ""),
            float(r["experiment_avg"]) if r["experiment_avg"] else "-",
            float(r["assignment_avg"]) if r["assignment_avg"] else "-",
            float(r["exam_score"]) if r["exam_score"] else "-",
            float(r["total_score"]) if r["total_score"] else "-",
            r.get("grade_letter", "-"),
            f"{r['rank_in_class']}/{r['total_students']}" if r["rank_in_class"] else "-",
            str(r["calculated_at"])[:10] if r.get("calculated_at") else "-",
        ]
        for col, val in enumerate(values, 1):
            cell = ws.cell(row=row_num, column=col, value=val)
            cell.alignment = CELL_ALIGNMENT
            cell.border = THIN_BORDER
            cell.font = Font(name="微软雅黑", size=10)

            # 等级颜色
            if col == 8:
                letter = str(val)
                if letter == "F":
                    cell.font = Font(name="微软雅黑", size=10, color="FF0000", bold=True)
                elif letter in ("A+", "A"):
                    cell.font = Font(name="微软雅黑", size=10, color="008000", bold=True)
        row_num += 1

    # === 汇总统计 ===
    row_num += 1
    ws.merge_cells(start_row=row_num, start_column=1, end_row=row_num, end_column=3)
    ws.cell(row=row_num, column=1, value="统计信息").font = Font(name="微软雅黑", bold=True, size=11)

    # 基本统计
    scores = [
        float(r["total_score"]) for r in rows
        if r["total_score"] is not None
    ]
    if scores:
        avg_score = sum(scores) / len(scores)
        pass_count = sum(1 for s in scores if s >= 60)
        row_num += 1

        stats = [
            ("学生总数", len(rows)),
            ("平均分", round(avg_score, 2)),
            ("最高分", round(max(scores), 2)),
            ("最低分", round(min(scores), 2)),
            ("及格率", f"{round(pass_count / len(scores) * 100, 1)}%"),
        ]

        for label, value in stats:
            ws.cell(row=row_num, column=1, value=label).font = Font(name="微软雅黑", size=10, bold=True)
            ws.cell(row=row_num, column=3, value=value).font = Font(name="微软雅黑", size=10)
            row_num += 1

    # === 列宽 ===
    col_widths = [6, 14, 12, 12, 12, 12, 12, 8, 12, 14]
    for col, width in enumerate(col_widths, 1):
        ws.column_dimensions[get_column_letter(col)].width = width

    # 行高
    ws.row_dimensions[1].height = 30
    ws.row_dimensions[4].height = 22

    # 写入 bytes
    output = io.BytesIO()
    wb.save(output)
    output.seek(0)
    data = output.getvalue()

    # 记录导出日志
    try:
        await execute(
            """INSERT INTO grade_export_logs
               (course_id, class_id, exported_by, export_type, export_format, row_count)
             VALUES ($1,$2,$3,$4,'XLSX',$5)""",
            course_id, class_id, exported_by, export_type, len(rows),
        )
    except Exception as e:
        logger.warning(f"记录导出日志失败: {e}")

    return data


async def get_export_logs(course_id: Optional[int] = None, limit: int = 20) -> list[dict]:
    """查询导出日志"""
    if course_id:
        rows = await fetch_all(
            """SELECT * FROM grade_export_logs
               WHERE course_id=$1
               ORDER BY created_at DESC LIMIT $2""",
            course_id, limit,
        )
    else:
        rows = await fetch_all(
            """SELECT * FROM grade_export_logs
               ORDER BY created_at DESC LIMIT $1""",
            limit,
        )

    return [
        {
            "id": r["id"],
            "course_id": r["course_id"],
            "class_id": r["class_id"],
            "exported_by": r["exported_by"],
            "export_type": r["export_type"],
            "row_count": r["row_count"],
            "created_at": str(r["created_at"]),
        }
        for r in rows
    ]
