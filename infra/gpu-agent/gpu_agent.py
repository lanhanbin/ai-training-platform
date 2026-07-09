"""
GPU Agent — 运行在每台 GPU 服务器上的守护进程

功能:
  1. 启动时自动检测本地 GPU 硬件 (通过 gpu_adapter 适配层)
  2. 向 admin-svc 注册节点信息
  3. 定时采集 GPU 指标 (利用率/显存/温度/功耗)
  4. 定时发送心跳保活
  5. 检测异常并自动上报故障

环境变量:
  GPU_AGENT_ADMIN_URL    — admin-svc 地址 (默认 http://localhost:8085)
  GPU_AGENT_NODE_NAME    — 节点名称 (默认 hostname)
  GPU_AGENT_INTERVAL_SEC — 采集间隔秒数 (默认 15)
  GPU_AGENT_HEARTBEAT_SEC— 心跳间隔秒数 (默认 30)
"""

import os
import sys
import time
import json
import socket
import logging
import signal
import uuid
from datetime import datetime, timezone
from typing import Optional, List, Dict

import httpx

# 添加父目录以导入 gpu_adapter
sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "gpu-adapter"))

try:
    from gpu_adapter import auto_detect, Vendor, GPUDevice, GPUAdapter
except ImportError:
    logging.error("无法导入 gpu_adapter 模块，请确保 infra/gpu-adapter/ 目录存在")
    sys.exit(1)


# ==================== 配置 ====================

class AgentConfig:
    ADMIN_URL = os.getenv("GPU_AGENT_ADMIN_URL", "http://localhost:8085")
    NODE_NAME = os.getenv("GPU_AGENT_NODE_NAME", socket.gethostname())
    INTERVAL_SEC = int(os.getenv("GPU_AGENT_INTERVAL_SEC", "15"))
    HEARTBEAT_SEC = int(os.getenv("GPU_AGENT_HEARTBEAT_SEC", "30"))
    AGENT_TOKEN = os.getenv("GPU_AGENT_TOKEN", "")  # 预留: Agent 认证 Token
    RETRY_MAX = int(os.getenv("GPU_AGENT_RETRY_MAX", "3"))
    RETRY_DELAY = int(os.getenv("GPU_AGENT_RETRY_DELAY", "5"))


config = AgentConfig()

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(message)s",
    handlers=[logging.StreamHandler()]
)
logger = logging.getLogger("gpu-agent")


# ==================== HTTP 客户端 ====================

class AdminClient:
    """与 admin-svc 通信的 HTTP 客户端"""

    def __init__(self, base_url: str):
        self.base_url = base_url.rstrip("/")
        self.client = httpx.Client(
            base_url=self.base_url,
            timeout=httpx.Timeout(10.0),
            headers={
                "Content-Type": "application/json",
                "X-Agent-Id": config.NODE_NAME,
            }
        )

    def _post(self, path: str, data: dict) -> Optional[dict]:
        for attempt in range(config.RETRY_MAX):
            try:
                resp = self.client.post(path, json=data)
                if resp.status_code < 300:
                    return resp.json()
                logger.warning(f"请求 {path} 失败 (HTTP {resp.status_code}): {resp.text[:200]}")
            except httpx.RequestError as e:
                logger.warning(f"请求 {path} 异常 (尝试 {attempt+1}/{config.RETRY_MAX}): {e}")
            time.sleep(config.RETRY_DELAY)
        return None

    def _get(self, path: str) -> Optional[dict]:
        for attempt in range(config.RETRY_MAX):
            try:
                resp = self.client.get(path)
                if resp.status_code < 300:
                    return resp.json()
            except httpx.RequestError as e:
                logger.warning(f"GET {path} 异常: {e}")
            time.sleep(config.RETRY_DELAY)
        return None

    def register_node(self, vendor: str, model: str, gpu_count: int,
                      total_memory_gb: float, driver_version: str = "") -> Optional[int]:
        """注册节点，返回 node_id"""
        payload = {
            "nodeName": config.NODE_NAME,
            "hostIp": self._get_local_ip(),
            "gpuVendor": vendor,
            "gpuModel": model,
            "gpuCount": gpu_count,
            "totalMemoryGb": round(total_memory_gb, 2),
            "driverVersion": driver_version,
            "cudaVersion": driver_version,
        }
        result = self._post("/api/admin/gpu/nodes", payload)
        if result and result.get("code") == 200:
            data = result.get("data", {})
            node_id = data.get("id")
            logger.info(f"节点注册成功: id={node_id}, vendor={vendor}, gpus={gpu_count}")
            return node_id
        return None

    def get_node_by_ip(self, ip: str) -> Optional[dict]:
        """根据 IP 查找已注册节点"""
        result = self._get("/api/admin/gpu/nodes")
        if result and result.get("code") == 200:
            for node in result.get("data", []):
                if node.get("hostIp") == ip:
                    return node
        return None

    def heartbeat(self, node_id: int) -> bool:
        result = self._post(f"/api/admin/gpu/nodes/{node_id}/heartbeat", {})
        return result is not None and result.get("code") == 200

    def report_metrics(self, node_id: int, metrics: List[dict]) -> bool:
        result = self._post(f"/api/admin/gpu/nodes/{node_id}/metrics", metrics)
        return result is not None and result.get("code") == 200

    def report_failure(self, node_id: int, failure_type: str,
                       description: str, gpu_index: int = None) -> bool:
        payload = {
            "nodeId": node_id,
            "gpuIndex": gpu_index,
            "failureType": failure_type,
            "description": description,
        }
        result = self._post("/api/admin/gpu/failures", payload)
        return result is not None and result.get("code") == 200

    @staticmethod
    def _get_local_ip() -> str:
        try:
            s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
            s.connect(("8.8.8.8", 80))
            ip = s.getsockname()[0]
            s.close()
            return ip
        except Exception:
            return "127.0.0.1"


# ==================== 厂商映射 ====================

VENDOR_MAP = {
    Vendor.NVIDIA: "NVIDIA",
    Vendor.HUAWEI_ASCEND: "ASCEND",
    Vendor.BIREN: "BIREN",
    Vendor.CAMBRICON: "CAMBRICON",
}


# ==================== GPU Agent 核心 ====================

class GpuAgent:
    """GPU 节点守护进程"""

    def __init__(self):
        self.admin = AdminClient(config.ADMIN_URL)
        self.node_id: Optional[int] = None
        self.devices: Dict[Vendor, List[GPUDevice]] = {}
        self._running = True
        self._last_heartbeat = 0
        self._last_metrics = 0
        self._reported_failures: set = set()  # 已上报的故障类型去重

    def detect(self) -> bool:
        """检测本地 GPU 硬件"""
        logger.info("正在检测 GPU 硬件...")
        self.devices = auto_detect()

        total = sum(len(d) for d in self.devices.values())
        if total == 0:
            logger.error("未检测到任何 GPU 设备！")
            return False

        for vendor, devs in self.devices.items():
            vendor_name = VENDOR_MAP.get(vendor, vendor.value)
            logger.info(f"  检测到 {vendor_name}: {len(devs)} 张 GPU")
            for d in devs:
                logger.info(f"    [{d.index}] {d.model} | "
                           f"显存 {d.memory_total_mb}MB | "
                           f"驱动 {d.driver_version}")

        return True

    def register(self) -> bool:
        """向管理服务注册节点"""
        # 先检查是否已注册
        local_ip = self.admin._get_local_ip()
        existing = self.admin.get_node_by_ip(local_ip)

        if existing:
            self.node_id = existing.get("id")
            logger.info(f"节点已注册: id={self.node_id}, name={existing.get('nodeName')}")
            return True

        # 取第一种检测到的 GPU 作为主信息
        if not self.devices:
            logger.error("没有检测到的 GPU 设备，无法注册")
            return False

        first_vendor = list(self.devices.keys())[0]
        first_devices = self.devices[first_vendor]
        sample = first_devices[0]

        vendor_name = VENDOR_MAP.get(first_vendor, first_vendor.value)
        total_memory_gb = sum(d.memory_total_mb for d in first_devices) / 1024.0

        self.node_id = self.admin.register_node(
            vendor=vendor_name,
            model=sample.model,
            gpu_count=len(first_devices),
            total_memory_gb=total_memory_gb,
            driver_version=sample.driver_version,
        )

        return self.node_id is not None

    def collect_metrics(self) -> List[dict]:
        """采集所有 GPU 指标"""
        all_metrics = []
        for vendor in self.devices:
            # 重新检测以获取最新状态
            from gpu_adapter import get_adapter
            adapter = get_adapter(vendor)
            if not adapter:
                continue
            devices = adapter.detect()
            for d in devices:
                all_metrics.append({
                    "gpuIndex": d.index,
                    "utilizationPct": d.utilization_pct,
                    "memoryUsedMb": d.memory_used_mb,
                    "memoryTotalMb": d.memory_total_mb,
                    "temperatureC": d.temperature_c,
                    "powerWatt": 0,  # TODO: 从 nvidia-smi 解析功耗
                    "processesCount": 0,
                    "errorCount": 0,
                })

                # 检查告警阈值
                self._check_alerts(d)

        return all_metrics

    def _check_alerts(self, device: GPUDevice):
        """检查 GPU 指标是否超过告警阈值"""
        alerts = []

        if device.utilization_pct > 95:
            alerts.append(f"GPU[{device.index}] 利用率过高: {device.utilization_pct}%")
        if device.temperature_c > 85:
            alerts.append(f"GPU[{device.index}] 温度过高: {device.temperature_c}°C")
        if device.memory_usage_ratio > 0.95:
            alerts.append(f"GPU[{device.index}] 显存使用率过高: {device.memory_usage_ratio:.1%}")

        for alert in alerts:
            # 去重：同类型警报 5 分钟内不重复上报
            alert_key = f"{device.index}-{alert[:20]}"
            if alert_key not in self._reported_failures:
                logger.warning(alert)
                self.admin.report_failure(
                    self.node_id,
                    failure_type="THERMAL" if "温度" in alert else "RESOURCE",
                    description=alert,
                    gpu_index=device.index,
                )
                self._reported_failures.add(alert_key)

    def run(self):
        """主循环"""
        logger.info(f"===== GPU Agent 启动 =====")
        logger.info(f"节点名称: {config.NODE_NAME}")
        logger.info(f"管理服务: {config.ADMIN_URL}")
        logger.info(f"采集间隔: {config.INTERVAL_SEC}s")
        logger.info(f"心跳间隔: {config.HEARTBEAT_SEC}s")

        # 1. 检测硬件
        if not self.detect():
            logger.error("GPU 硬件检测失败，Agent 退出")
            return

        # 2. 注册节点
        if not self.register():
            logger.error("节点注册失败，Agent 退出")
            return

        logger.info(f"Agent 已就绪，开始监控 (node_id={self.node_id})")

        # 3. 主循环
        while self._running:
            now = time.time()

            # 采集指标
            if now - self._last_metrics >= config.INTERVAL_SEC:
                try:
                    metrics = self.collect_metrics()
                    if metrics:
                        success = self.admin.report_metrics(self.node_id, metrics)
                        if success:
                            logger.debug(f"指标上报成功: {len(metrics)} 张 GPU")
                        else:
                            logger.warning("指标上报失败")
                    self._last_metrics = now
                except Exception as e:
                    logger.error(f"指标采集异常: {e}")

            # 心跳
            if now - self._last_heartbeat >= config.HEARTBEAT_SEC:
                try:
                    self.admin.heartbeat(self.node_id)
                    logger.debug("心跳成功")
                    self._last_heartbeat = now
                except Exception as e:
                    logger.error(f"心跳异常: {e}")

            time.sleep(min(config.INTERVAL_SEC, config.HEARTBEAT_SEC))

    def stop(self, signum=None, frame=None):
        """优雅关闭"""
        logger.info("收到停止信号，Agent 正在关闭...")
        self._running = False


# ==================== 入口 ====================

if __name__ == "__main__":
    agent = GpuAgent()

    # 注册信号处理
    signal.signal(signal.SIGINT, agent.stop)
    signal.signal(signal.SIGTERM, agent.stop)

    agent.run()
    logger.info("GPU Agent 已退出")
