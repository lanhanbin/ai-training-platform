package com.aitp.admin.controller;

import com.aitp.admin.entity.GpuFailure;
import com.aitp.admin.entity.GpuMetric;
import com.aitp.admin.entity.GpuNode;
import com.aitp.admin.service.GpuNodeService;
import com.aitp.shared.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/admin/gpu")
@RequiredArgsConstructor
public class GpuNodeController {

    private final GpuNodeService gpuNodeService;

    // ==================== 资源池概览 ====================

    @GetMapping("/overview")
    public ApiResponse<Map<String, Object>> overview() {
        return ApiResponse.success(gpuNodeService.getPoolOverview());
    }

    @GetMapping("/nodes-with-metrics")
    public ApiResponse<List<Map<String, Object>>> nodesWithMetrics() {
        return ApiResponse.success(gpuNodeService.getNodesWithMetrics());
    }

    // ==================== 节点 CRUD ====================

    @GetMapping("/nodes")
    public ApiResponse<List<GpuNode>> listNodes() {
        return ApiResponse.success(gpuNodeService.listAll());
    }

    @GetMapping("/nodes/{id}")
    public ApiResponse<GpuNode> getNode(@PathVariable Long id) {
        return gpuNodeService.getById(id)
                .map(ApiResponse::success)
                .orElse(ApiResponse.error(404, "GPU 节点不存在"));
    }

    @PostMapping("/nodes")
    public ApiResponse<GpuNode> registerNode(@RequestBody GpuNode node) {
        try {
            return ApiResponse.success(gpuNodeService.register(node));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    @PutMapping("/nodes/{id}")
    public ApiResponse<GpuNode> updateNode(@PathVariable Long id, @RequestBody GpuNode node) {
        try {
            return ApiResponse.success(gpuNodeService.update(id, node));
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    @DeleteMapping("/nodes/{id}")
    public ApiResponse<Void> deleteNode(@PathVariable Long id) {
        try {
            gpuNodeService.delete(id);
            return ApiResponse.success(null);
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    // ==================== 心跳 ====================

    @PostMapping("/nodes/{id}/heartbeat")
    public ApiResponse<Void> heartbeat(@PathVariable Long id) {
        gpuNodeService.heartbeat(id);
        return ApiResponse.success(null);
    }

    // ==================== 指标 ====================

    @PostMapping("/nodes/{id}/metrics")
    public ApiResponse<Void> reportMetrics(@PathVariable Long id, @RequestBody List<GpuMetric> metrics) {
        try {
            gpuNodeService.reportMetrics(id, metrics);
            return ApiResponse.success(null);
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    @GetMapping("/nodes/{id}/metrics")
    public ApiResponse<List<GpuMetric>> getMetrics(@PathVariable Long id,
                                                    @RequestParam(defaultValue = "5") int minutes) {
        return ApiResponse.success(gpuNodeService.getRecentMetrics(id, minutes));
    }

    @GetMapping("/nodes/{id}/metrics/latest")
    public ApiResponse<List<GpuMetric>> getLatestMetrics(@PathVariable Long id) {
        return ApiResponse.success(gpuNodeService.getLatestMetrics(id));
    }

    // ==================== 故障 ====================

    @PostMapping("/failures")
    public ApiResponse<GpuFailure> reportFailure(@RequestBody GpuFailure failure) {
        return ApiResponse.success(gpuNodeService.reportFailure(failure));
    }

    @GetMapping("/failures")
    public ApiResponse<List<GpuFailure>> listFailures(@RequestParam(required = false) Long nodeId) {
        if (nodeId != null) {
            return ApiResponse.success(gpuNodeService.getNodeFailures(nodeId));
        }
        return ApiResponse.success(gpuNodeService.getUnresolvedFailures());
    }

    @PutMapping("/failures/{id}/resolve")
    public ApiResponse<Void> resolveFailure(@PathVariable Long id) {
        gpuNodeService.resolveFailure(id);
        return ApiResponse.success(null);
    }

    // ==================== 健康检查 ====================

    @GetMapping("/health")
    public ApiResponse<Map<String, Object>> health() {
        var overview = gpuNodeService.getPoolOverview();
        long online = (long) overview.get("onlineNodes");
        long total = (long) overview.get("totalNodes");
        String healthStatus = total == 0 ? "NO_NODES" : (online == total ? "HEALTHY" : "DEGRADED");
        return ApiResponse.success(Map.of(
                "status", healthStatus,
                "onlineNodes", online,
                "totalNodes", total
        ));
    }
}
