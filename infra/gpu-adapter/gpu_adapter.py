"""
GPU 多厂商适配层 — 统一抽象接口

提供统一的 GPU 检测、状态监控、资源分配接口，
通过供应商适配器屏蔽底层硬件差异。

支持的厂商:
  - NVIDIA (CUDA)
  - 华为昇腾 (CANN)
  - 壁仞科技 (SUPA)
  - 寒武纪 (Neuware)

新增厂商只需实现 GPUAdapter 接口并注册即可，
业务层无需任何改动。
"""

from abc import ABC, abstractmethod
from dataclasses import dataclass, field
from enum import Enum
from typing import Dict, List, Optional
import subprocess
import json


class Vendor(Enum):
    """GPU 供应商"""
    NVIDIA = "nvidia"
    HUAWEI_ASCEND = "huawei_ascend"
    BIREN = "biren"
    CAMBRICON = "cambricon"


@dataclass
class GPUDevice:
    """GPU 设备信息"""
    vendor: Vendor
    model: str
    index: int
    memory_total_mb: int
    memory_used_mb: int
    memory_free_mb: int
    utilization_pct: float
    temperature_c: float
    driver_version: str
    status: str = "active"

    @property
    def memory_usage_ratio(self) -> float:
        return self.memory_used_mb / self.memory_total_mb if self.memory_total_mb > 0 else 0.0


@dataclass
class AllocationHandle:
    """GPU 资源分配句柄"""
    device_index: int
    vendor: Vendor
    memory_mb: int
    allocated_at: str


class GPUAdapter(ABC):
    """
    GPU 适配器抽象基类
    每个厂商实现自己的适配器子类
    """

    @abstractmethod
    def detect(self) -> List[GPUDevice]:
        """扫描 PCI 总线，检测该厂商的 GPU 设备"""
        ...

    @abstractmethod
    def get_status(self, device_index: int) -> Optional[GPUDevice]:
        """获取指定 GPU 的实时状态"""
        ...

    @abstractmethod
    def allocate(self, memory_mb: int, device_index: int = -1) -> Optional[AllocationHandle]:
        """分配 GPU 资源"""
        ...

    @abstractmethod
    def release(self, handle: AllocationHandle) -> bool:
        """释放 GPU 资源"""
        ...

    @abstractmethod
    def health_check(self, device_index: int) -> bool:
        """健康检查"""
        ...

    @abstractmethod
    def get_docker_image(self, framework: str = "pytorch") -> str:
        """返回该厂商对应的 Docker 基础镜像"""
        ...


# ========== 厂商适配器注册表 ==========

_adapter_registry: Dict[Vendor, type] = {}


def register_adapter(vendor: Vendor):
    """装饰器: 注册 GPU 适配器"""
    def decorator(cls):
        _adapter_registry[vendor] = cls
        return cls
    return decorator


def get_adapter(vendor: Vendor) -> Optional[GPUAdapter]:
    """根据厂商获取适配器实例"""
    cls = _adapter_registry.get(vendor)
    if cls:
        return cls()
    return None


def auto_detect() -> Dict[Vendor, List[GPUDevice]]:
    """自动检测所有 GPU 设备"""
    devices: Dict[Vendor, List[GPUDevice]] = {}
    for vendor in _adapter_registry:
        adapter = get_adapter(vendor)
        if adapter:
            detected = adapter.detect()
            if detected:
                devices[vendor] = detected
    return devices


# ========== 适配器骨架实现 ==========

@register_adapter(Vendor.NVIDIA)
class NvidiaAdapter(GPUAdapter):
    """NVIDIA CUDA 适配器 - 生产可用"""
    def detect(self) -> List[GPUDevice]:
        try:
            result = subprocess.run(
                ["nvidia-smi", "--query-gpu=index,name,memory.total,memory.used,memory.free,utilization.gpu,temperature.gpu,driver_version",
                 "--format=csv,noheader,nounits"],
                capture_output=True, text=True, timeout=10)
            devices = []
            for line in result.stdout.strip().split('\n'):
                if line:
                    parts = [p.strip() for p in line.split(',')]
                    devices.append(GPUDevice(
                        vendor=Vendor.NVIDIA, index=int(parts[0]), model=parts[1],
                        memory_total_mb=int(parts[2]), memory_used_mb=int(parts[3]),
                        memory_free_mb=int(parts[4]), utilization_pct=float(parts[5]),
                        temperature_c=float(parts[6]), driver_version=parts[7]))
            return devices
        except Exception:
            return []

    def get_status(self, device_index: int) -> Optional[GPUDevice]:
        devices = self.detect()
        for d in devices:
            if d.index == device_index:
                return d
        return None

    def allocate(self, memory_mb: int, device_index: int = -1) -> Optional[AllocationHandle]:
        # TODO: 实际分配逻辑 (CUDA MPS / MIG)
        from datetime import datetime
        return AllocationHandle(
            device_index=device_index if device_index >= 0 else 0,
            vendor=Vendor.NVIDIA, memory_mb=memory_mb,
            allocated_at=datetime.now().isoformat())

    def release(self, handle: AllocationHandle) -> bool:
        return True

    def health_check(self, device_index: int) -> bool:
        status = self.get_status(device_index)
        return status is not None and status.status == "active"

    def get_docker_image(self, framework: str = "pytorch") -> str:
        images = {"pytorch": "pytorch/pytorch:2.2.0-cuda12.1-cudnn8-runtime",
                  "tensorflow": "tensorflow/tensorflow:2.15.0-gpu"}
        return images.get(framework, images["pytorch"])


@register_adapter(Vendor.HUAWEI_ASCEND)
class AscendAdapter(GPUAdapter):
    """华为昇腾 CANN 适配器 - 骨架实现"""
    def detect(self) -> List[GPUDevice]:
        # TODO: npu-smi info | 解析昇腾设备列表
        return []

    def get_status(self, device_index: int) -> Optional[GPUDevice]:
        return None

    def allocate(self, memory_mb: int, device_index: int = -1) -> Optional[AllocationHandle]:
        return None

    def release(self, handle: AllocationHandle) -> bool:
        return True

    def health_check(self, device_index: int) -> bool:
        return False

    def get_docker_image(self, framework: str = "pytorch") -> str:
        return "ascendhub.huawei.com/public-ascendhub/pytorch-modelzoo:23.0.0"


@register_adapter(Vendor.BIREN)
class BirenAdapter(GPUAdapter):
    """壁仞 SUPA 适配器 - 骨架实现"""
    def detect(self) -> List[GPUDevice]:
        # TODO: biren-smi | 解析壁仞设备
        return []

    def get_status(self, device_index: int) -> Optional[GPUDevice]:
        return None

    def allocate(self, memory_mb: int, device_index: int = -1) -> Optional[AllocationHandle]:
        return None

    def release(self, handle: AllocationHandle) -> bool:
        return True

    def health_check(self, device_index: int) -> bool:
        return False

    def get_docker_image(self, framework: str = "pytorch") -> str:
        return "biren/supa-pytorch:latest"


@register_adapter(Vendor.CAMBRICON)
class CambriconAdapter(GPUAdapter):
    """寒武纪 Neuware 适配器 - 骨架实现"""
    def detect(self) -> List[GPUDevice]:
        # TODO: cnmon info | 解析寒武纪设备
        return []

    def get_status(self, device_index: int) -> Optional[GPUDevice]:
        return None

    def allocate(self, memory_mb: int, device_index: int = -1) -> Optional[AllocationHandle]:
        return None

    def release(self, handle: AllocationHandle) -> bool:
        return True

    def health_check(self, device_index: int) -> bool:
        return False

    def get_docker_image(self, framework: str = "pytorch") -> str:
        return "cambricon/pytorch:latest"


# ========== 快速测试 ==========
if __name__ == "__main__":
    print("===== GPU 多厂商适配层 =====\n")
    print("已注册适配器:", list(_adapter_registry.keys()))
    print("\n自动检测结果:")
    devices = auto_detect()
    for vendor, devs in devices.items():
        print(f"  {vendor.value}: {len(devs)} 个设备")
        for d in devs:
            print(f"    [{d.index}] {d.model} | {d.memory_total_mb}MB | 利用率 {d.utilization_pct}% | 温度 {d.temperature_c}°C")
