package com.aitp.admin.service;

import com.aitp.admin.entity.SecurityAlert;
import com.aitp.admin.repository.SecurityAlertRepository;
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
public class SecurityAlertService {

    private final SecurityAlertRepository securityAlertRepository;

    // ==================== 告警查询 ====================

    public Page<SecurityAlert> search(Long userId, String alertType, String severity,
                                       Boolean isHandled, LocalDateTime startTime, LocalDateTime endTime,
                                       Pageable pageable) {
        return securityAlertRepository.search(userId, alertType, severity, isHandled, startTime, endTime, pageable);
    }

    public Page<SecurityAlert> listUnhandled(Pageable pageable) {
        return securityAlertRepository.findByIsHandledFalseOrderByCreatedAtDesc(pageable);
    }

    public Optional<SecurityAlert> getById(Long id) {
        return securityAlertRepository.findById(id);
    }

    // ==================== 告警处理 ====================

    @Transactional
    public SecurityAlert handleAlert(Long alertId, Long handledBy) {
        SecurityAlert alert = securityAlertRepository.findById(alertId)
                .orElseThrow(() -> new NoSuchElementException("安全告警不存在: " + alertId));

        alert.setIsHandled(true);
        alert.setHandledBy(handledBy);
        alert.setHandledAt(LocalDateTime.now());

        log.info("安全告警已处理: id={}, type={}, severity={}", alertId, alert.getAlertType(), alert.getSeverity());
        return securityAlertRepository.save(alert);
    }

    @Transactional
    public SecurityAlert createAlert(SecurityAlert alert) {
        return securityAlertRepository.save(alert);
    }

    // ==================== 统计 ====================

    public Map<String, Object> getAlertStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalUnhandled", securityAlertRepository.countByIsHandledFalse());
        stats.put("bySeverity", securityAlertRepository.countUnhandledBySeverity());
        return stats;
    }
}
