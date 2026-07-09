#!/bin/bash
# ============================================
# AI 通识实训平台 — 离线一键安装脚本
# ============================================
# 前置条件:
#   1. 目标服务器已安装 Docker 24+ 和 Docker Compose
#   2. 已安装 NVIDIA/CANN/SUPA/Neuware GPU 驱动
#   3. offline-package/ 目录完整
# ============================================

set -e

SCRIPT_DIR=$(cd "$(dirname "$0")" && pwd)
echo "===== AI 通识实训平台 一键安装 ====="
echo "安装目录: ${SCRIPT_DIR}"
echo ""

# ===== 1. 系统检查 =====
echo "[1/8] 系统环境检查..."

# 检查 Docker
if ! command -v docker &> /dev/null; then
    echo "❌ 未检测到 Docker，请先安装 Docker 24+"
    exit 1
fi
echo "✅ Docker $(docker --version | awk '{print $3}' | tr -d ',')"

# 检查磁盘空间
FREE_GB=$(df -BG . | tail -1 | awk '{print $4}' | tr -d 'G')
if [ "$FREE_GB" -lt 200 ]; then
    echo "⚠️  可用磁盘空间不足 200GB (当前: ${FREE_GB}GB)，可能空间不够"
fi
echo "✅ 可用磁盘空间: ${FREE_GB}GB"

# ===== 2. GPU 自动检测 =====
echo "[2/8] GPU 自动检测..."
GPU_VENDOR="none"

if command -v nvidia-smi &> /dev/null; then
    GPU_VENDOR="nvidia"
    echo "✅ 检测到 NVIDIA GPU:"
    nvidia-smi --query-gpu=name --format=csv,noheader | head -3
elif command -v npu-smi &> /dev/null; then
    GPU_VENDOR="ascend"
    echo "✅ 检测到华为昇腾 NPU"
elif command -v biren-smi &> /dev/null; then
    GPU_VENDOR="biren"
    echo "✅ 检测到壁仞 GPU"
elif command -v cnmon &> /dev/null; then
    GPU_VENDOR="cambricon"
    echo "✅ 检测到寒武纪 MLU"
else
    echo "⚠️  未检测到 GPU，将以 CPU 模式运行（仅开发调试）"
    echo "   生产环境请至少配备一张 GPU"
fi

# ===== 3. 导入 Docker 镜像 =====
echo "[3/8] 导入 Docker 镜像..."
for tarfile in ${SCRIPT_DIR}/images/*.tar; do
    echo "  导入: $(basename $tarfile)"
    docker load -i "$tarfile"
done

# ===== 4. 安装模型权重 =====
echo "[4/8] 安装模型权重..."
if [ -d "${SCRIPT_DIR}/models/deepseek-7b" ] && [ "$(ls -A ${SCRIPT_DIR}/models/deepseek-7b)" ]; then
    echo "  复制 DeepSeek 模型..."
    mkdir -p /data/models/deepseek-7b
    cp -r ${SCRIPT_DIR}/models/deepseek-7b/* /data/models/deepseek-7b/
fi
if [ -d "${SCRIPT_DIR}/models/qwen-7b" ] && [ "$(ls -A ${SCRIPT_DIR}/models/qwen-7b)" ]; then
    echo "  复制 Qwen 模型..."
    mkdir -p /data/models/qwen-7b
    cp -r ${SCRIPT_DIR}/models/qwen-7b/* /data/models/qwen-7b/
fi
if [ -d "${SCRIPT_DIR}/models/chatglm3-6b" ] && [ "$(ls -A ${SCRIPT_DIR}/models/chatglm3-6b)" ]; then
    echo "  复制 ChatGLM 模型..."
    mkdir -p /data/models/chatglm3-6b
    cp -r ${SCRIPT_DIR}/models/chatglm3-6b/* /data/models/chatglm3-6b/
fi

# ===== 5. 初始化数据库 =====
echo "[5/8] 初始化数据库..."
if [ -d "${SCRIPT_DIR}/data" ]; then
    mkdir -p /data/postgres/init
    cp ${SCRIPT_DIR}/data/*.sql /data/postgres/init/
fi

# ===== 6. 启动服务 =====
echo "[6/8] 启动服务..."
cd ${SCRIPT_DIR}
docker compose -f docker-compose.prod.yml up -d

# ===== 7. 等待服务就绪 =====
echo "[7/8] 等待服务就绪..."
sleep 10
echo "  检查 PostgreSQL..."
for i in $(seq 1 30); do
    if docker exec aitp-postgres pg_isready -U aitp -d ai_training &>/dev/null; then
        echo "  ✅ PostgreSQL 就绪"
        break
    fi
    sleep 2
done

echo "  检查 MinIO..."
curl -sf http://localhost:9000/minio/health/live >/dev/null && echo "  ✅ MinIO 就绪"

echo "  检查 vLLM..."
curl -sf http://localhost:8000/health >/dev/null && echo "  ✅ vLLM 就绪" || echo "  ⚠️  vLLM 尚未就绪 (模型加载中...)"

# ===== 8. 安装完成 =====
echo "[8/8] 安装完成!"
echo ""
echo "========================================="
echo "  AI 通识实训平台 安装成功!"
echo "========================================="
echo ""
echo "  访问地址: http://$(hostname -I | awk '{print $1}')"
echo "  默认账号:"
echo "    学生: student001 / 123456"
echo "    教师: teacher001 / 123456"
echo "    管理员: admin / 123456"
echo ""
echo "  后续步骤:"
echo "    1. 登录管理端 → 系统配置 → 修改默认密码"
echo "    2. 管理端 → 用户管理 → 导入师生账号"
echo "    3. 教师端 → 课程模板库 → 复制预置课程"
echo "    4. 学生端 → 开始实训!"
echo ""
