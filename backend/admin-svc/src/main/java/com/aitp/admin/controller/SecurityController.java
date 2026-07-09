package com.aitp.admin.controller;

import com.aitp.admin.entity.SecurityAlert;
import com.aitp.admin.service.SecurityAlertService;
import com.aitp.shared.dto.ApiResponse;
import com.aitp.shared.security.AuthContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/admin/security")
@RequiredArgsConstructor
public class SecurityController {

    private final SecurityAlertService securityAlertService;

    // ==================== 查询 ====================

    @GetMapping("/alerts")
    public ApiResponse<Page<SecurityAlert>> listAlerts(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String alertType,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) Boolean isHandled,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        return ApiResponse.success(
                securityAlertService.search(userId, alertType, severity, isHandled, startTime, endTime, pageable));
    }

    @GetMapping("/alerts/unhandled")
    public ApiResponse<Page<SecurityAlert>> listUnhandled(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        return ApiResponse.success(securityAlertService.listUnhandled(pageable));
    }

    @GetMapping("/alerts/{id}")
    public ApiResponse<SecurityAlert> getAlert(@PathVariable Long id) {
        return securityAlertService.getById(id)
                .map(ApiResponse::success)
                .orElse(ApiResponse.error(404, "安全告警不存在"));
    }

    // ==================== 处理 ====================

    @PutMapping("/alerts/{id}/handle")
    public ApiResponse<SecurityAlert> handleAlert(@PathVariable Long id) {
        try {
            Long handlerId = Long.parseLong(AuthContext.getUserId());
            return ApiResponse.success(securityAlertService.handleAlert(id, handlerId));
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    // ==================== 新增 ====================

    @PostMapping("/alerts")
    public ApiResponse<SecurityAlert> createAlert(@RequestBody SecurityAlert alert) {
        return ApiResponse.success(securityAlertService.createAlert(alert));
    }

    // ==================== 统计 ====================

    @GetMapping("/stats")
    public ApiResponse<Map<String, Object>> getStats() {
        return ApiResponse.success(securityAlertService.getAlertStats());
    }
}
