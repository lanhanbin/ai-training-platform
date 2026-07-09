package com.aitp.lab.controller;

import com.aitp.lab.dto.LabDTO.*;
import com.aitp.lab.service.ContainerService;
import com.aitp.shared.dto.ApiResponse;
import com.aitp.shared.security.AuthContext;
import com.aitp.shared.security.annotation.RequirePermission;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/labs/instances")
@RequiredArgsConstructor
public class ContainerController {

    private final ContainerService containerService;

    @PostMapping("/start/{experimentId}")
    @RequirePermission("lab:start")
    public ApiResponse<InstanceVO> start(@PathVariable Long experimentId,
                                          @Valid @RequestBody InstanceStartReq req) {
        Long userId = Long.valueOf(AuthContext.getUserId());
        return ApiResponse.ok(containerService.startExperiment(experimentId, userId, req));
    }

    @PostMapping("/{instanceId}/stop")
    public ApiResponse<InstanceVO> stop(@PathVariable Long instanceId) {
        Long userId = Long.valueOf(AuthContext.getUserId());
        return ApiResponse.ok(containerService.stopExperiment(instanceId, userId));
    }

    @PostMapping("/{instanceId}/pause")
    public ApiResponse<Void> pause(@PathVariable Long instanceId) {
        Long userId = Long.valueOf(AuthContext.getUserId());
        containerService.pauseExperiment(instanceId, userId);
        return ApiResponse.ok();
    }

    @PostMapping("/{instanceId}/resume")
    public ApiResponse<InstanceVO> resume(@PathVariable Long instanceId) {
        Long userId = Long.valueOf(AuthContext.getUserId());
        return ApiResponse.ok(containerService.resumeExperiment(instanceId, userId));
    }

    @GetMapping("/{instanceId}")
    public ApiResponse<InstanceVO> getStatus(@PathVariable Long instanceId) {
        Long userId = Long.valueOf(AuthContext.getUserId());
        return ApiResponse.ok(containerService.getStatus(instanceId, userId));
    }

    @GetMapping("/my")
    public ApiResponse<List<InstanceVO>> getMyInstances(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        Long userId = Long.valueOf(AuthContext.getUserId());
        return ApiResponse.ok(containerService.getMyInstances(userId, page, pageSize));
    }

    @GetMapping("/my/course/{courseId}")
    public ApiResponse<List<InstanceVO>> getMyCourseInstances(@PathVariable Long courseId) {
        Long userId = Long.valueOf(AuthContext.getUserId());
        return ApiResponse.ok(containerService.getMyCourseInstances(userId, courseId));
    }

    @PostMapping("/{instanceId}/actions")
    public ApiResponse<Void> logAction(@PathVariable Long instanceId,
                                        @Valid @RequestBody ActionLogReq req) {
        Long userId = Long.valueOf(AuthContext.getUserId());
        containerService.logAction(instanceId, userId, req);
        return ApiResponse.ok();
    }
}
