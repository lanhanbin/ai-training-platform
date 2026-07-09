package com.aitp.admin.service;

import com.aitp.admin.entity.GpuFailure;
import com.aitp.admin.entity.GpuMetric;
import com.aitp.admin.entity.GpuNode;
import com.aitp.admin.repository.GpuFailureRepository;
import com.aitp.admin.repository.GpuMetricRepository;
import com.aitp.admin.repository.GpuNodeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class GpuNodeService {

    private final GpuNodeRepository gpuNodeRepository;
    private final GpuMetricRepository gpuMetricRepository;
    private final GpuFailureRepository gpuFailureRepository;

    // ==================== 节点管理 ====================

    public List<GpuNode> listAll() {
        return gpuNodeRepository.findAll();
    }

    public Optional<GpuNode> getById(Long id) {
        return gpuNodeRepository.findById(id);
    }

    public Optional<GpuNode> getByHostIp(String hostIp) {
        return gpuNodeRepository.findByHostIp(hostIp);
    }

    @Transactional
    public GpuNode register(GpuNode node) {
        // 检查 IP 是否已存在
        gpuNodeRepository.findByHostIp(node.getHostIp()).ifPresent(existing -> {
            throw new IllegalArgumentException("该 IP 地址已注册节点: " + existing.getNodeName());
        });
        // 检查名称是否重复
        gpuNodeRepository.findByNodeName(node.getNodeName()).ifPresent(existing -> {
            throw new IllegalArgumentException("节点名称已存在: " + existing.getNodeName());
        });

        node.setStatus("ONLINE");
        node.setLastHeartbeat(LocalDateTime.now());
        return gpuNodeRepository.save(node);
    }

    @Transactional
    public GpuNode update(Long id, GpuNode update) {
        GpuNode node = gpuNodeRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("GPU 节点不存在: " + id));

        if (update.getNodeName() != null) node.setNodeName(update.getNodeName());
        if (update.getHostIp() != null) node.setHostIp(update.getHostIp());
        if (update.getGpuVendor() != null) node.setGpuVendor(update.getGpuVendor());
        if (update.getGpuModel() != null) node.setGpuModel(update.getGpuModel());
        if (update.getGpuCount() != null) node.setGpuCount(update.getGpuCount());
        if (update.getTotalMemoryGb() != null) node.setTotalMemoryGb(update.getTotalMemoryGb());
        if (update.getDriverVersion() != null) node.setDriverVersion(update.getDriverVersion());
        if (update.getCudaVersion() != null) node.setCudaVersion(update.getCudaVersion());
        if (update.getRackLocation() != null) node.setRackLocation(update.getRackLocation());
        if (update.getStatus() != null) node.setStatus(update.getStatus());

        return gpuNodeRepository.save(node);
    }

    @Transactional
    public void delete(Long id) {
        if (!gpuNodeRepository.existsById(id)) {
            throw new NoSuchElementException("GPU 节点不存在: " + id);
        }
        gpuNodeRepository.deleteById(id);
    }

    // ==================== 心跳检测 ====================

    @Transactional
    public void heartbeat(Long id) {
        gpuNodeRepository.updateHeartbeat(id, "ONLINE", LocalDateTime.now());
    }

    @Transactional
    public void heartbeat(String hostIp) {
        gpuNodeRepository.findByHostIp(hostIp).ifPresent(node -> {
            gpuNodeRepository.updateHeartbeat(node.getId(), "ONLINE", LocalDateTime.now());
        });
    }

    @Transactional
    public int checkStaleNodes(int timeoutMinutes) {
        LocalDateTime threshold = LocalDateTime.now().minusMinutes(timeoutMinutes);
        List<GpuNode> staleNodes = gpuNodeRepository.findStaleNodes(threshold);
        for (GpuNode node : staleNodes) {
            node.setStatus("OFFLINE");
            gpuNodeRepository.save(node);
            log.warn("GPU 节点 {} ({}) 心跳超时，标记为离线", node.getNodeName(), node.getHostIp());
        }
        return staleNodes.size();
    }

    // ==================== 监控指标 ====================

    @Transactional
    public void reportMetrics(Long nodeId, List<GpuMetric> metrics) {
        if (!gpuNodeRepository.existsById(nodeId)) {
            throw new NoSuchElementException("GPU 节点不存在: " + nodeId);
        }
        for (GpuMetric metric : metrics) {
            metric.setNodeId(nodeId);
            metric.setRecordedAt(LocalDateTime.now());
        }
        gpuMetricRepository.saveAll(metrics);
        // 同时更新心跳
        gpuNodeRepository.updateHeartbeat(nodeId, "ONLINE", LocalDateTime.now());
    }

    public List<GpuMetric> getLatestMetrics(Long nodeId) {
        return gpuMetricRepository.findLatestByNode(nodeId);
    }

    public List<GpuMetric> getRecentMetrics(Long nodeId, int minutes) {
        LocalDateTime since = LocalDateTime.now().minusMinutes(minutes);
        return gpuMetricRepository.findRecentByNodeId(nodeId, since);
    }

    // ==================== 故障管理 ====================

    @Transactional
    public GpuFailure reportFailure(GpuFailure failure) {
        failure.setResolved(false);
        return gpuFailureRepository.save(failure);
    }

    public List<GpuFailure> getUnresolvedFailures() {
        return gpuFailureRepository.findByResolvedFalseOrderByCreatedAtDesc();
    }

    public List<GpuFailure> getNodeFailures(Long nodeId) {
        return gpuFailureRepository.findByNodeIdOrderByCreatedAtDesc(nodeId);
    }

    @Transactional
    public void resolveFailure(Long failureId) {
        gpuFailureRepository.findById(failureId).ifPresent(f -> {
            f.setResolved(true);
            f.setResolvedAt(LocalDateTime.now());
            gpuFailureRepository.save(f);
        });
    }

    // ==================== 资源池概览 ====================

    public Map<String, Object> getPoolOverview() {
        Map<String, Object> overview = new LinkedHashMap<>();

        long totalNodes = gpuNodeRepository.count();
        long onlineNodes = gpuNodeRepository.countOnline();
        long offlineNodes = gpuNodeRepository.countByStatus("OFFLINE");
        long errorNodes = gpuNodeRepository.countByStatus("ERROR");

        overview.put("totalNodes", totalNodes);
        overview.put("onlineNodes", onlineNodes);
        overview.put("offlineNodes", offlineNodes);
        overview.put("errorNodes", errorNodes);

        // 按厂商统计
        List<Object[]> vendorStats = gpuNodeRepository.countByVendor();
        List<Map<String, Object>> vendors = vendorStats.stream().map(row -> {
            Map<String, Object> v = new LinkedHashMap<>();
            v.put("vendor", row[0]);
            v.put("count", row[1]);
            return v;
        }).collect(Collectors.toList());
        overview.put("byVendor", vendors);

        // 未解决故障
        overview.put("unresolvedFailures", gpuFailureRepository.findByResolvedFalseOrderByCreatedAtDesc().size());

        return overview;
    }

    /**
     * 获取所有节点及其最新指标（用于前端仪表板）
     */
    public List<Map<String, Object>> getNodesWithMetrics() {
        List<GpuNode> nodes = gpuNodeRepository.findAll();
        return nodes.stream().map(node -> {
            Map<String, Object> info = new LinkedHashMap<>();
            info.put("id", node.getId());
            info.put("nodeName", node.getNodeName());
            info.put("hostIp", node.getHostIp());
            info.put("gpuVendor", node.getGpuVendor());
            info.put("gpuModel", node.getGpuModel());
            info.put("gpuCount", node.getGpuCount());
            info.put("totalMemoryGb", node.getTotalMemoryGb());
            info.put("status", node.getStatus());
            info.put("lastHeartbeat", node.getLastHeartbeat());

            // 最新指标
            List<GpuMetric> metrics = gpuMetricRepository.findLatestByNode(node.getId());
            info.put("metrics", metrics);
            info.put("failureCount", gpuFailureRepository.countByNodeIdAndResolvedFalse(node.getId()));

            return info;
        }).collect(Collectors.toList());
    }
}
