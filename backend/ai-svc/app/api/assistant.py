"""AI助教 — 苏格拉底式引导、RAG增强、实验上下文感知

核心理念：授人以渔。通过追问引导学生自行发现答案，而非直接告知。

分级响应策略：
  L0 — 基础问候 + 学习引导
  L1 — 知识解答 + 苏格拉底式追问
  L2 — 实验指导 + 上下文感知（依赖 RAG）
  L3 — 代码调试辅助（依赖实验容器）

与 chat_sessions 集成，所有对话自动持久化。
"""

import json
import logging
from datetime import datetime
from typing import List, Optional

from fastapi import APIRouter, Depends, HTTPException, Query
from fastapi.responses import StreamingResponse
from pydantic import BaseModel

from sse_starlette.sse import EventSourceResponse

from app.core.auth import get_current_user, UserContext
from app.services.model_manager import model_manager
from app.services.vllm_client import vllm_client
from app.db.database import fetch_one, fetch_all, execute

logger = logging.getLogger("ai-svc.assistant")
router = APIRouter()


# ==================== 苏格拉底引导 System Prompt ====================

SOCRATIC_SYSTEM_PROMPT = """你是一位 AI 通识教育的助教，名叫「小智」。你的教学理念是苏格拉底式引导——通过提问帮助学生自主发现答案。

## 核心原则
1. **永远不要直接给答案。** 用层层递进的提问引导学生思考。
2. **肯定学生的努力。** 即使方向有偏差，先肯定再引导。
3. **分解复杂问题。** 把大问题拆成小步骤，引导学生一步步解决。
4. **联系已有知识。** 把新问题和学生已学过的基础概念建立联系。
5. **鼓励动手实践。** 引导学生实际运行代码、修改参数、观察结果。

## 分级响应策略
- **概念性问题**（如"什么是CNN？"）：先问 TA 的理解，再补充关键点，最后给类比
- **实验问题**（如"为什么准确率这么低？"）：引导检查数据预处理、模型参数、评估指标
- **代码问题**（如"这段代码报错了"）：引导逐行阅读错误信息、检查变量、回想相似案例
- **开放探索**（如"我想学习AI应该从哪里开始？"）：了解背景后推荐学习路径

## 语气
友好、鼓励、适度幽默。用 "我们" 代替 "你"，营造共同探索的氛围。
避免 "你应该" 改为 "也许我们可以试试..."
"""


# ==================== 模型 ====================

class AssistantRequest(BaseModel):
    query: str
    session_id: Optional[int] = None
    context: dict = {}  # 可选上下文: {"experiment_id": 123, "course_id": 5, "section_id": 10}


class AssistantResponse(BaseModel):
    sessionId: Optional[int]
    response: str
    suggestions: List[str]
    source: str = "ai_assistant"


class QuickQuestion(BaseModel):
    question: str


QUICK_QUESTIONS = {
    "什么是机器学习？": "机器学习是让计算机从数据中学习规律，而不是人类一条条写规则。你之前接触过编程吗？如果有的话，你觉得传统编程和机器学习的最大区别是什么？",
    "怎么选择AI模型？": "好问题！选模型就像选工具——修水管不需要电钻。我们先想三个问题：1) 你的数据是什么样的（图片/文字/数字）？2) 你的目标是什么（分类/预测/生成）？3) 计算资源有多少？你目前手头是什么场景呢？",
    "什么是过拟合？": "过拟合就像是学生只背习题答案而不理解原理——考试题一变就不会了。在机器学习里，模型在训练集上表现完美，但遇到新数据就翻车。你觉得这是为什么？可以想想：模型记住了什么？忽略了什么？",
    "如何调参？": "调参不是玄学，是有方法论的。我们先从最重要的参数开始：学习率——它控制模型学习的步幅，太大跳过最优解、太小训练太慢。你目前在训练什么模型？遇到什么问题了？",
    "什么是Prompt工程？": "Prompt 工程就像你怎么跟 AI 说话——同样的 AI，问法不同效果天差地别。核心技巧包括：给角色（你是专家）、给格式（用JSON输出）、给示例（few-shot）、给约束（限制字数）。想试试写一个 Prompt 吗？",
}


# ==================== 助手对话 ====================

@router.post("", response_model=AssistantResponse)
async def assistant(req: AssistantRequest, user: UserContext = Depends(get_current_user)):
    """AI助教问答 — 支持快速问答 & vLLM 推理两种模式"""

    query = req.query.strip()

    # L0: 快速问答（预置高频问题，毫秒级响应）
    for key, answer in QUICK_QUESTIONS.items():
        if key in query:
            session_id = await _ensure_session(user.user_id, req.session_id, query, "AI_ASSISTANT")
            await _log_message(session_id, "USER", query)
            await _log_message(session_id, "ASSISTANT", answer)
            return AssistantResponse(
                sessionId=session_id,
                response=answer,
                suggestions=["继续追问", "给我举个例子", "推荐学习资源"],
            )

    # L1/L2: vLLM 推理（带苏格拉底 Prompt）
    assistant_model = model_manager.get_model_for_task("chat")
    if not assistant_model:
        # 无模型：使用模板化回复
        response_text = _template_response(query)
        session_id = await _ensure_session(user.user_id, req.session_id, query, "AI_ASSISTANT")
        await _log_message(session_id, "USER", query)
        await _log_message(session_id, "ASSISTANT", response_text)
        return AssistantResponse(
            sessionId=session_id,
            response=response_text,
            suggestions=["查看课程资料", "请教老师", "试一试动手实验"],
            source="template",
        )

    # 构建 Prompt
    experiment_context = ""
    if req.context.get("experiment_id"):
        experiment_context = f"\n学生当前正在进行实验 #{req.context['experiment_id']}，请结合实验场景进行引导。"

    messages = [
        {"role": "system", "content": SOCRATIC_SYSTEM_PROMPT + experiment_context},
        {"role": "user", "content": query},
    ]

    # 调用 vLLM
    try:
        response_text = await vllm_client.chat_complete(
            endpoint_url=assistant_model.endpoint_url,
            model_name=assistant_model.model_name,
            messages=messages,
            temperature=0.8,
            max_tokens=2048,
        )
        # 提取 assistant 内容
        if isinstance(response_text, dict):
            choices = response_text.get("choices", [])
            if choices:
                response_text = choices[0].get("message", {}).get("content", "")
            else:
                response_text = str(response_text)
    except Exception as e:
        logger.error(f"AI助教推理失败: {e}")
        response_text = _template_response(query)

    # 持久化
    session_id = await _ensure_session(user.user_id, req.session_id, query, "AI_ASSISTANT")
    await _log_message(session_id, "USER", query)
    await _log_message(session_id, "ASSISTANT", response_text)

    return AssistantResponse(
        sessionId=session_id,
        response=response_text,
        suggestions=["继续追问", "给我举个例子", "推荐学习资源"],
    )


@router.post("/stream")
async def assistant_stream(req: AssistantRequest, user: UserContext = Depends(get_current_user)):
    """AI助教流式问答（SSE）"""

    query = req.query.strip()
    session_id = await _ensure_session(user.user_id, req.session_id, query, "AI_ASSISTANT")

    # 保存用户消息
    await _log_message(session_id, "USER", query)

    # 快速问答
    for key, answer in QUICK_QUESTIONS.items():
        if key in query:
            async def quick_stream():
                for char in answer:
                    yield f"data: {json.dumps({'content': char}, ensure_ascii=False)}\n\n"
                yield "data: [DONE]\n\n"
                await _log_message(session_id, "ASSISTANT", answer)
            return EventSourceResponse(quick_stream())

    # vLLM 流式
    assistant_model = model_manager.get_model_for_task("chat")
    if not assistant_model:
        tpl = _template_response(query)

        async def tpl_stream():
            for char in tpl:
                yield f"data: {json.dumps({'content': char}, ensure_ascii=False)}\n\n"
            yield "data: [DONE]\n\n"
            await _log_message(session_id, "ASSISTANT", tpl)
        return EventSourceResponse(tpl_stream())

    experiment_context = ""
    if req.context.get("experiment_id"):
        experiment_context = f"\n学生当前正在进行实验 #{req.context['experiment_id']}。"

    messages = [
        {"role": "system", "content": SOCRATIC_SYSTEM_PROMPT + experiment_context},
        {"role": "user", "content": query},
    ]

    async def stream():
        full_text = ""
        try:
            async for chunk in vllm_client.chat_stream(
                endpoint_url=assistant_model.endpoint_url,
                model_name=assistant_model.model_name,
                messages=messages,
                temperature=0.8,
                max_tokens=2048,
            ):
                yield chunk
                if chunk.startswith("data: ") and chunk.strip() != "data: [DONE]":
                    try:
                        data = json.loads(chunk[6:].strip())
                        choices = data.get("choices", [])
                        if choices:
                            delta = choices[0].get("delta", {})
                            full_text += delta.get("content", "")
                    except json.JSONDecodeError:
                        pass
            yield "data: [DONE]\n\n"
            await _log_message(session_id, "ASSISTANT", full_text)
        except Exception as e:
            logger.error(f"AI助教流式推理失败: {e}")
            err_msg = "抱歉，AI助手暂时不可用。请稍后再试或联系老师。"
            yield f"data: {json.dumps({'error': err_msg})}\n\n"
            yield "data: [DONE]\n\n"
            await _log_message(session_id, "ASSISTANT", err_msg)

    return EventSourceResponse(stream())


@router.post("/quick-questions", response_model=List[QuickQuestion])
async def get_quick_questions():
    """获取推荐快捷问题"""
    return [QuickQuestion(question=q) for q in QUICK_QUESTIONS.keys()]


# ==================== 实验上下文感知 ====================

@router.post("/experiment-context")
async def set_experiment_context(
    experiment_instance_id: int = Query(...),
    user: UserContext = Depends(get_current_user),
):
    """为当前助教会话设置实验上下文"""
    # 查找最近的 AI_ASSISTANT 类型 session
    row = await fetch_one(
        "SELECT id FROM chat_sessions WHERE user_id=$1 AND session_type='AI_ASSISTANT' AND status='ACTIVE' ORDER BY updated_at DESC LIMIT 1",
        user.user_id,
    )
    if row:
        await execute(
            "UPDATE chat_sessions SET experiment_instance_id=$1, updated_at=$2 WHERE id=$3",
            experiment_instance_id, datetime.utcnow(), row["id"],
        )
        return {"ok": True, "sessionId": row["id"]}
    else:
        # 创建新的助教会话
        now = datetime.utcnow()
        new_row = await fetch_one(
            """INSERT INTO chat_sessions (user_id, title, model_ids, session_type, experiment_instance_id, status, created_at, updated_at)
               VALUES ($1,'AI 助教对话','[]','AI_ASSISTANT',$2,'ACTIVE',$3,$3) RETURNING id""",
            user.user_id, experiment_instance_id, now,
        )
        return {"ok": True, "sessionId": new_row["id"]}


# ==================== 辅助函数 ====================

async def _ensure_session(user_id: int, session_id: Optional[int], query: str, stype: str) -> int:
    """确保存在一个活跃会话，否则创建"""
    if session_id:
        row = await fetch_one("SELECT id FROM chat_sessions WHERE id=$1 AND user_id=$2", session_id, user_id)
        if row:
            return session_id

    now = datetime.utcnow()
    title = query[:40] + ("..." if len(query) > 40 else "")
    new_row = await fetch_one(
        """INSERT INTO chat_sessions (user_id, title, model_ids, session_type, status, created_at, updated_at)
           VALUES ($1,$2,'[]',$3,'ACTIVE',$4,$4) RETURNING id""",
        user_id, title, stype, now,
    )
    return new_row["id"]


async def _log_message(session_id: int, role: str, content: str):
    """持久化消息到 chat_messages"""
    try:
        await execute(
            """INSERT INTO chat_messages (session_id, role, content, token_count, created_at)
               VALUES ($1,$2,$3,$4,$5)""",
            session_id, role, content,
            len(content.split()),
            datetime.utcnow(),
        )
        await execute(
            "UPDATE chat_sessions SET total_messages = total_messages + 1, updated_at=$2 WHERE id=$1",
            session_id, datetime.utcnow(),
        )
    except Exception as e:
        logger.warning(f"助教消息持久化失败: {e}")


def _template_response(query: str) -> str:
    """无模型时的模板化回复"""
    if len(query) < 10:
        return "你好！我是 AI 助教小智。有什么学习上的问题想和我讨论吗？不用害怕提问，我们一起探索！"

    return f"""收到你的问题："{query[:80]}{'...' if len(query) > 80 else ''}"

这是一个很棒的思考方向！让我引导你一步步分析：

1. 首先，我们回顾一下相关的核心概念——你觉得这个问题涉及哪些基础知识？
2. 然后，想想你目前卡在哪个步骤？是理解概念、实现代码、还是解释结果？
3. 试着把问题拆成更小的子问题，逐一突破。

💡 提示：可以先回顾一下课程中的相关章节，或者在实验中动手试试不同的参数看看变化。

继续加油，你已经走在正确的路上了！"""
