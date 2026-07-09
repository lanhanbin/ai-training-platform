# GPU Agent Dockerfile
# 部署到每台 GPU 服务器上运行
#
# 构建: docker build -t aitp/gpu-agent:latest -f infra/gpu-agent/Dockerfile .
# 运行: docker run -d --name gpu-agent --network host \
#          -e GPU_AGENT_ADMIN_URL=http://admin-svc:8085 \
#          -e GPU_AGENT_NODE_NAME=gpu-node-01 \
#          --gpus all aitp/gpu-agent:latest

FROM python:3.11-slim

WORKDIR /app

# 安装系统依赖
RUN apt-get update && apt-get install -y --no-install-recommends \
    curl \
    && rm -rf /var/lib/apt/lists/*

# 复制 Agent 代码
COPY infra/gpu-agent/requirements.txt /app/requirements.txt
RUN pip install --no-cache-dir -r requirements.txt

COPY infra/gpu-agent/gpu_agent.py /app/gpu_agent.py
COPY infra/gpu-adapter/gpu_adapter.py /app/gpu_adapter.py

# 健康检查
HEALTHCHECK --interval=30s --timeout=5s --retries=3 \
    CMD curl -sf http://localhost:8085/api/admin/gpu/health || exit 1

CMD ["python", "-u", "gpu_agent.py"]
