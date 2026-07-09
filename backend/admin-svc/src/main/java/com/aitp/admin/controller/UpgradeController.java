package com.aitp.admin.controller;

import com.aitp.admin.entity.SystemUpgrade;
import com.aitp.admin.service.UpgradeService;
import com.aitp.shared.dto.ApiResponse;
import com.aitp.shared.security.AuthContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/admin/upgrade")
@RequiredArgsConstructor
public class UpgradeController {

    private final UpgradeService upgradeService;

    // ==================== 查询 ====================

    @GetMapping
    public ApiResponse<Page<SystemUpgrade>> listUpgrades(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        return ApiResponse.success(upgradeService.listUpgrades(pageable));
    }

    @GetMapping("/{id}")
    public ApiResponse<SystemUpgrade> getUpgrade(@PathVariable Long id) {
        return upgradeService.getById(id)
                .map(ApiResponse::success)
                .orElse(ApiResponse.error(404, "升级记录不存在"));
    }

    @GetMapping("/recent")
    public ApiResponse<List<SystemUpgrade>> getRecentUpgrades() {
        return ApiResponse.success(upgradeService.getRecentUpgrades());
    }

    @GetMapping("/major")
    public ApiResponse<List<SystemUpgrade>> getMajorUpgrades() {
        return ApiResponse.success(upgradeService.getMajorUpgrades());
    }

    // ==================== 创建 ====================

    @PostMapping
    public ApiResponse<SystemUpgrade> createUpgrade(@RequestBody SystemUpgrade upgrade) {
        try {
            upgrade.setExecutedBy(Long.parseLong(AuthContext.getUserId()));
            return ApiResponse.success(upgradeService.createUpgrade(upgrade));
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    // ==================== 状态变更 ====================

    @PutMapping("/{id}/start")
    public ApiResponse<SystemUpgrade> startUpgrade(@PathVariable Long id) {
        try {
            return ApiResponse.success(upgradeService.startUpgrade(id));
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    @PutMapping("/{id}/complete")
    public ApiResponse<SystemUpgrade> completeUpgrade(@PathVariable Long id, @RequestBody Map<String, Integer> body) {
        try {
            return ApiResponse.success(upgradeService.completeUpgrade(id,
                    body.getOrDefault("durationMinutes", 0)));
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    @PutMapping("/{id}/rollback")
    public ApiResponse<SystemUpgrade> rollbackUpgrade(@PathVariable Long id) {
        try {
            return ApiResponse.success(upgradeService.rollbackUpgrade(id));
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteUpgrade(@PathVariable Long id) {
        try {
            upgradeService.deleteUpgrade(id);
            return ApiResponse.success(null);
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }
}
