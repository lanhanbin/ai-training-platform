package com.aitp.admin.service;

import com.aitp.admin.entity.AuditLog;
import com.aitp.admin.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    // ==================== 写入审计日志 ====================

    @Transactional
    public void log(String userId, String username, String userRole, String action, String module,
                    String targetType, Long targetId, String detail, String ipAddress, String userAgent,
                    String result, String errorMessage) {

        AuditLog logEntry = AuditLog.builder()
                .userId(userId != null ? Long.parseLong(userId) : null)
                .username(username)
                .userRole(userRole)
                .action(action)
                .module(module)
                .targetType(targetType)
                .targetId(targetId)
                .detail(detail != null ? detail : "{}")
                .ipAddress(ipAddress)
                .userAgent(userAgent)
                .result(result != null ? result : "SUCCESS")
                .errorMessage(errorMessage)
                .build();

        auditLogRepository.save(logEntry);
    }

    // ==================== 查询 ====================

    public Page<AuditLog> search(Long userId, String username, String module, String action,
                                  String result, LocalDateTime startTime, LocalDateTime endTime,
                                  Pageable pageable) {
        return auditLogRepository.search(userId, username, module, action, result, startTime, endTime, pageable);
    }

    public Optional<AuditLog> getById(Long id) {
        return auditLogRepository.findById(id);
    }

    // ==================== 统计分析 ====================

    public Map<String, Object> getAuditStats(LocalDateTime since) {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalToday", auditLogRepository.count());
        stats.put("failedToday", auditLogRepository.countFailedSince(since));
        stats.put("byModule", auditLogRepository.countByModule());

        List<Object[]> dailyCounts = auditLogRepository.dailyCount(since);
        List<Map<String, Object>> dailyData = new ArrayList<>();
        for (Object[] row : dailyCounts) {
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("date", row[0]);
            point.put("count", row[1]);
            dailyData.add(point);
        }
        stats.put("dailyTrend", dailyData);

        return stats;
    }
}
