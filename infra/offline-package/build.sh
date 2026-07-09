#!/bin/bash
# ============================================
# AI 通识实训平台 — 离线部署包制作脚本
# ============================================
# 用途: 将平台所有组件打包为离线部署包
# 输出: offline-package/ 目录，含镜像tar、模型权重、K8s清单、默认配置
# ============================================

set -e

OFFLINE_DIR="offline-package"
VERSION=$(git describe --tags --always 2>/dev/null || echo "dev")

echo "===== AI 通识实训平台 离线部署包制作 ====="
echo "版本: ${VERSION}"
echo ""

# ===== 1. 创建输出目录 =====
echo "[1/6] 创建输出目录..."
rm -rf ${OFFLINE_DIR}
mkdir -p ${OFFLINE_DIR}/{images,models,k8s,config,data,docs}

# ===== 2. 导出 Docker 镜像 =====
echo "[2/6] 导出 Docker 镜像..."
IMAGES=(
    "ai-training/frontend:${VERSION}"
    "ai-training/gateway:${VERSION}"
    "ai-training/edu-svc:${VERSION}"
    "ai-training/lab-svc:${VERSION}"
    "ai-training/ai-svc:${VERSION}"
    "ai-training/eval-svc:${VERSION}"
    "ai-training/admin-svc:${VERSION}"
    "nginx:1.25-alpine"
    "postgres:15-alpine"
    "redis:7-alpine"
    "minio/minio:latest"
    "rabbitmq:3-management-alpine"
    "elasticsearch:8.12.2"
    "nacos/nacos-server:v2.3.0"
    "milvusdb/milvus:v2.3.3"
)

for img in "${IMAGES[@]}"; do
    fname=$(echo "$img" | tr '/:' '_')
    echo "  导出: $img -> ${fname}.tar"
    docker save "$img" -o "${OFFLINE_DIR}/images/${fname}.tar"
done

# ===== 3. 复制模型权重 (可选) =====
echo "[3/6] 复制模型权重..."
# 模型由用户自行提供，这里仅创建目录结构
mkdir -p ${OFFLINE_DIR}/models/{deepseek-7b,qwen-7b,chatglm3-6b}
echo "  (模型权重文件由用户自行放入 models/ 目录)"
echo "  请将 HuggingFace 模型目录复制到:"
echo "    ${OFFLINE_DIR}/models/deepseek-7b/"
echo "    ${OFFLINE_DIR}/models/qwen-7b/"
echo "    ${OFFLINE_DIR}/models/chatglm3-6b/"

# ===== 4. 复制 Kubernetes 部署清单 =====
echo "[4/6] 复制 Kubernetes 部署清单..."
cp ../k8s/*.yml ${OFFLINE_DIR}/k8s/ 2>/dev/null || echo "  (K8s 清单将在 Phase 6 完善)"

# ===== 5. 复制默认配置 =====
echo "[5/6] 复制默认配置..."
cat > ${OFFLINE_DIR}/config/application.yml << 'EOF'
# AI 通识实训平台 — 默认配置
server:
  host: "0.0.0.0"
  base_url: "http://localhost"

database:
  host: "localhost"
  port: 5432
  name: "ai_training"
  user: "aitp"
  password: "CHANGE_ME"

redis:
  host: "localhost"
  port: 6379
  password: "CHANGE_ME"

models:
  deepseek:
    path: "/data/models/deepseek-7b"
    device: "auto"
  qwen:
    path: "/data/models/qwen-7b"
    device: "auto"
  chatglm:
    path: "/data/models/chatglm3-6b"
    device: "auto"
EOF

# ===== 6. 复制种子数据 =====
echo "[6/6] 复制种子数据..."
cp ../docker-compose/init-db/*.sql ${OFFLINE_DIR}/data/

echo ""
echo "===== 打包完成 ====="
echo "输出目录: ${OFFLINE_DIR}/"
echo "预估大小: $(du -sh ${OFFLINE_DIR} 2>/dev/null || echo '计算中...')"
echo ""
echo "部署步骤:"
echo "  1. 将整个 offline-package/ 目录复制到目标服务器"
echo "  2. 执行 install.sh 一键部署"
echo "  3. 浏览器访问 http://<服务器IP> 开始使用"
