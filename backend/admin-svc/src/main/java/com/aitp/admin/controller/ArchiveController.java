package com.aitp.admin.controller;

import com.aitp.admin.entity.ArchivePolicy;
import com.aitp.admin.entity.SemesterArchive;
import com.aitp.admin.service.ArchiveService;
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
@RequestMapping("/api/admin/archive")
@RequiredArgsConstructor
public class ArchiveController {

    private final ArchiveService archiveService;

    // ==================== 归档记录 ====================

    @GetMapping
    public ApiResponse<Page<SemesterArchive>> listArchives(
            @RequestParam(required = false) Long semesterId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        return ApiResponse.success(archiveService.listArchives(semesterId, pageable));
    }

    @GetMapping("/{id}")
    public ApiResponse<SemesterArchive> getArchive(@PathVariable Long id) {
        return archiveService.getArchiveById(id)
                .map(ApiResponse::success)
                .orElse(ApiResponse.error(404, "归档记录不存在"));
    }

    @GetMapping("/course/{courseId}")
    public ApiResponse<List<SemesterArchive>> getArchivesByCourse(@PathVariable Long courseId) {
        return ApiResponse.success(archiveService.getArchivesByCourse(courseId));
    }

    @PostMapping
    public ApiResponse<SemesterArchive> createArchive(@RequestBody SemesterArchive archive) {
        try {
            archive.setArchivedBy(Long.parseLong(AuthContext.getUserId()));
            return ApiResponse.success(archiveService.createArchive(archive));
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    @PutMapping("/{id}")
    public ApiResponse<SemesterArchive> updateArchive(@PathVariable Long id, @RequestBody SemesterArchive archive) {
        try {
            return ApiResponse.success(archiveService.updateArchive(id, archive));
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteArchive(@PathVariable Long id) {
        try {
            archiveService.deleteArchive(id);
            return ApiResponse.success(null);
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    // ==================== 归档策略 ====================

    @GetMapping("/policies")
    public ApiResponse<List<ArchivePolicy>> listPolicies() {
        return ApiResponse.success(archiveService.listPolicies());
    }

    @GetMapping("/policies/active")
    public ApiResponse<List<ArchivePolicy>> getActivePolicies() {
        return ApiResponse.success(archiveService.getActivePolicies());
    }

    @GetMapping("/policies/{id}")
    public ApiResponse<ArchivePolicy> getPolicy(@PathVariable Long id) {
        return archiveService.getPolicyById(id)
                .map(ApiResponse::success)
                .orElse(ApiResponse.error(404, "归档策略不存在"));
    }

    @PostMapping("/policies")
    public ApiResponse<ArchivePolicy> createPolicy(@RequestBody ArchivePolicy policy) {
        return ApiResponse.success(archiveService.createPolicy(policy));
    }

    @PutMapping("/policies/{id}")
    public ApiResponse<ArchivePolicy> updatePolicy(@PathVariable Long id, @RequestBody ArchivePolicy policy) {
        try {
            return ApiResponse.success(archiveService.updatePolicy(id, policy));
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    @PutMapping("/policies/{id}/toggle")
    public ApiResponse<ArchivePolicy> togglePolicy(@PathVariable Long id) {
        try {
            return ApiResponse.success(archiveService.togglePolicyStatus(id));
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    @DeleteMapping("/policies/{id}")
    public ApiResponse<Void> deletePolicy(@PathVariable Long id) {
        try {
            archiveService.deletePolicy(id);
            return ApiResponse.success(null);
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }
}
