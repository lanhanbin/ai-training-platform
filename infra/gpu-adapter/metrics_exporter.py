"""
GPU 监控指标导出器 (Prometheus Exporter)

暴露各厂商 GPU 的利用率、显存、温度、功耗等指标，
供 Prometheus 采集并在 Grafana 可视化。
"""

from prometheus_client import start_http_server, Gauge, Info
import time


# ===== 指标定义 =====
gpu_count = Gauge('aitp_gpu_count', 'GPU count', ['vendor'])
gpu_utilization = Gauge('aitp_gpu_utilization_pct', 'GPU utilization percentage', ['vendor', 'device_index'])
gpu_memory_total = Gauge('aitp_gpu_memory_total_mb', 'GPU total memory MB', ['vendor', 'device_index'])
gpu_memory_used = Gauge('aitp_gpu_memory_used_mb', 'GPU used memory MB', ['vendor', 'device_index'])
gpu_memory_free = Gauge('aitp_gpu_memory_free_mb', 'GPU free memory MB', ['vendor', 'device_index'])
gpu_temperature = Gauge('aitp_gpu_temperature_c', 'GPU temperature Celsius', ['vendor', 'device_index'])
gpu_info = Info('aitp_gpu_info', 'GPU device information', ['vendor', 'device_index'])


def collect_metrics(interval: int = 15):
    """定期采集 GPU 指标"""
    # TODO: 调用 auto_detect() 采集各厂商指标
    # vendor_stats = auto_detect()
    # for vendor, devices in vendor_stats.items():
    #     for d in devices:
    #         labels = {'vendor': d.vendor.value, 'device_index': str(d.index)}
    #         gpu_utilization.labels(**labels).set(d.utilization_pct)
    #         ...
    pass


if __name__ == "__main__":
    start_http_server(9100)
    print("GPU Metrics Exporter running on :9100")
    while True:
        collect_metrics()
        time.sleep(15)
