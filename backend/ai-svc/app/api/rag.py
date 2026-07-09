"""RAG 知识库检索"""
from fastapi import APIRouter
from pydantic import BaseModel

router = APIRouter()


class RAGQueryRequest(BaseModel):
    query: str
    knowledge_base_id: str = "default"


@router.post("/query")
async def rag_query(req: RAGQueryRequest):
    """RAG知识库检索 — TODO: 接入Milvus向量检索"""
    return {
        "query": req.query,
        "results": [
            {"content": "这是检索到的相关片段...", "score": 0.95},
        ],
    }
