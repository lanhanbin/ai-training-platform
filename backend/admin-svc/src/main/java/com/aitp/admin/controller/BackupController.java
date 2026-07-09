package com.aitp.admin.controller;

import com.aitp.admin.entity.BackupRecord;
import com.aitp.admin.service.BackupService;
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
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/admin/backup")
@RequiredArgsConstructor
public class BackupController {

    private final BackupService backupService;

    // ==================== 查询 ====================

    @GetMapping
    public ApiResponse<Page<BackupRecord>> listBackups(
            @RequestParam(required = false) String backupType,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(page, size, Sort.by("startedAt").descending());

        if (backupType != null || status != null || startTime != null || endTime != null) {
            return ApiResponse.success(backupService.search(backupType, status, startTime, endTime, pageable));
        }
        return ApiResponse.success(backupService.listBackups(pageable));
    }

    @GetMapping("/{id}")
    public ApiResponse<BackupRecord> getBackup(@PathVariable Long id) {
        return backupService.getById(id)
                .map(ApiResponse::success)
                .orElse(ApiResponse.error(404, "备份记录不存在"));
    }

    @GetMapping("/recent")
    public ApiResponse<List<BackupRecord>> getRecentBackups() {
        return ApiResponse.success(backupService.getRecentSuccessBackups());
    }

    // ==================== 创建 ====================

    @PostMapping
    public ApiResponse<BackupRecord> createBackup(@RequestBody BackupRecord record) {
        try {
            record.setCreatedBy(Long.parseLong(AuthContext.getUserId()));
            return ApiResponse.success(backupService.createBackup(record));
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    // ==================== 更新状态 ====================

    @PutMapping("/{id}/status")
    public ApiResponse<BackupRecord> updateStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        try {
            return ApiResponse.success(backupService.updateBackupStatus(
                    id,
                    (String) body.get("status"),
                    (String) body.get("errorMessage"),
                    (String) body.get("filePath"),
                    body.get("fileSizeMb") != null
                            ? Double.parseDouble(body.get("fileSizeMb").toString())
                            : null));
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteBackup(@PathVariable Long id) {
        try {
            backupService.deleteBackup(id);
            return ApiResponse.success(null);
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    // ==================== 统计 ====================

    @GetMapping("/stats")
    public ApiResponse<Map<String, Object>> getStats() {
        return ApiResponse.success(backupService.getBackupStats());
    }
}
