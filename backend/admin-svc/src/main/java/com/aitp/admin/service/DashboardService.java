package com.aitp.admin.service;

import com.aitp.admin.entity.*;
import com.aitp.admin.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final UserRepository userRepository;
    private final GpuNodeRepository gpuNodeRepository;
    private final GpuFailureRepository gpuFailureRepository;
    private final AuditLogRepository auditLogRepository;
    private final SecurityAlertRepository securityAlertRepository;
    private final BackupRecordRepository backupRecordRepository;
    private final SystemUpgradeRepository systemUpgradeRepository;

    public Map<String, Object> getDashboard() {
        Map<String, Object> dashboard = new LinkedHashMap<>();
        dashboard.put("generatedAt", LocalDateTime.now());

        // 用户概览
        Map<String, Object> userStats = new LinkedHashMap<>();
        userStats.put("total", userRepository.count());
        userStats.put("activeToday", userRepository.countActiveSince(LocalDateTime.now().minusDays(1)));
        userStats.put("newThisWeek", userRepository.countCreatedSince(LocalDateTime.now().minusDays(7)));
        List<Object[]> roleCounts = userRepository.countByRoles();
        Map<String, Long> byRole = new LinkedHashMap<>();
        for (Object[] row : roleCounts) {
            byRole.put((String) row[0], (Long) row[1]);
        }
        userStats.put("byRole", byRole);
        dashboard.put("users", userStats);

        // GPU 资源概览
        Map<String, Object> gpuStats = new LinkedHashMap<>();
        gpuStats.put("totalNodes", gpuNodeRepository.count());
        gpuStats.put("onlineNodes", gpuNodeRepository.countOnline());
        gpuStats.put("offlineNodes", gpuNodeRepository.countByStatus("OFFLINE"));
        gpuStats.put("errorNodes", gpuNodeRepository.countByStatus("ERROR"));
        gpuStats.put("unresolvedFailures", gpuFailureRepository.findByResolvedFalseOrderByCreatedAtDesc().size());
        List<Object[]> vendorCounts = gpuNodeRepository.countByVendor();
        Map<String, Long> byVendor = new LinkedHashMap<>();
        for (Object[] row : vendorCounts) {
            byVendor.put((String) row[0], (Long) row[1]);
        }
        gpuStats.put("byVendor", byVendor);
        dashboard.put("gpu", gpuStats);

        // 安全概览
        Map<String, Object> securityStats = new LinkedHashMap<>();
        securityStats.put("unhandledAlerts", securityAlertRepository.countByIsHandledFalse());
        securityStats.put("auditLogsToday", auditLogRepository.count());
        securityStats.put("failedOperations", auditLogRepository.countFailedSince(LocalDateTime.now().minusDays(1)));

        List<Object[]> unhandledBySeverity = securityAlertRepository.countUnhandledBySeverity();
        Map<String, Long> alertSeverity = new LinkedHashMap<>();
        for (Object[] row : unhandledBySeverity) {
            alertSeverity.put((String) row[0], (Long) row[1]);
        }
        securityStats.put("unhandledBySeverity", alertSeverity);
        dashboard.put("security", securityStats);

        // 系统状态
        Map<String, Object> systemStats = new LinkedHashMap<>();
        systemStats.put("successfulBackups", backupRecordRepository.countSuccessfulSince(LocalDateTime.now().minusDays(30)));
        List<SystemUpgrade> recentUpgrades = systemUpgradeRepository.findTop5ByOrderByCreatedAtDesc();
        List<Map<String, Object>> upgradeSummary = new ArrayList<>();
        for (SystemUpgrade u : recentUpgrades) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", u.getId());
            item.put("fromVersion", u.getFromVersion());
            item.put("toVersion", u.getToVersion());
            item.put("status", u.getStatus());
            item.put("createdAt", u.getCreatedAt());
            upgradeSummary.add(item);
        }
        systemStats.put("recentUpgrades", upgradeSummary);
        dashboard.put("system", systemStats);

        // 最近操作日志
        Page<AuditLog> recentLogs = auditLogRepository.findAll(
                PageRequest.of(0, 10, org.springframework.data.domain.Sort.by("createdAt").descending()));
        List<Map<String, Object>> activityFeed = new ArrayList<>();
        for (AuditLog log : recentLogs.getContent()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", log.getId());
            entry.put("username", log.getUsername());
            entry.put("action", log.getAction());
            entry.put("module", log.getModule());
            entry.put("result", log.getResult());
            entry.put("createdAt", log.getCreatedAt());
            activityFeed.add(entry);
        }
        dashboard.put("recentActivities", activityFeed);

        return dashboard;
    }

    /**
     * 轻量健康检查
     */
    public Map<String, Object> getHealthCheck() {
        Map<String, Object> health = new LinkedHashMap<>();
        health.put("timestamp", LocalDateTime.now());
        health.put("database", "OK");
        health.put("gpuNodesOnline", gpuNodeRepository.countOnline());
        health.put("unhandledAlerts", securityAlertRepository.countByIsHandledFalse());
        return health;
    }
}
