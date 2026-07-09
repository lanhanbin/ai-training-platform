package com.aitp.admin.controller;

import com.aitp.admin.entity.AuditLog;
import com.aitp.admin.service.AuditService;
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
@RequestMapping("/api/admin/audit")
@RequiredArgsConstructor
public class AuditController {

    private final AuditService auditService;

    // ==================== 查询 ====================

    @GetMapping("/logs")
    public ApiResponse<Page<AuditLog>> searchLogs(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String result,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        return ApiResponse.success(
                auditService.search(userId, username, module, action, result, startTime, endTime, pageable));
    }

    @GetMapping("/logs/{id}")
    public ApiResponse<AuditLog> getLogDetail(@PathVariable Long id) {
        return auditService.getById(id)
                .map(ApiResponse::success)
                .orElse(ApiResponse.error(404, "审计日志不存在"));
    }

    // ==================== 写入 (内部调用) ====================

    @PostMapping("/logs")
    public ApiResponse<Void> writeLog(@RequestBody Map<String, Object> body) {
        String userId = AuthContext.getUserId();
        String username = AuthContext.getUsername();
        String userRole = AuthContext.getRole();

        auditService.log(
                userId,
                username,
                userRole,
                (String) body.get("action"),
                (String) body.get("module"),
                (String) body.get("targetType"),
                body.get("targetId") != null ? Long.parseLong(body.get("targetId").toString()) : null,
                (String) body.get("detail"),
                (String) body.get("ipAddress"),
                (String) body.get("userAgent"),
                (String) body.getOrDefault("result", "SUCCESS"),
                (String) body.get("errorMessage")
        );
        return ApiResponse.success(null);
    }

    // ==================== 统计 ====================

    @GetMapping("/stats")
    public ApiResponse<Map<String, Object>> getStats(
            @RequestParam(defaultValue = "7") int days) {
        LocalDateTime since = LocalDateTime.now().minusDays(days);
        return ApiResponse.success(auditService.getAuditStats(since));
    }
}
