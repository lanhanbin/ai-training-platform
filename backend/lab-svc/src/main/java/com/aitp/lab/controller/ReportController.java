package com.aitp.lab.controller;

import com.aitp.lab.dto.LabDTO.*;
import com.aitp.lab.service.ReportService;
import com.aitp.shared.dto.ApiResponse;
import com.aitp.shared.security.AuthContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/labs/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/instance/{instanceId}")
    public ApiResponse<ReportVO> getByInstance(@PathVariable Long instanceId) {
        Long userId = Long.valueOf(AuthContext.getUserId());
        return ApiResponse.ok(reportService.getByInstance(instanceId, userId));
    }

    @PostMapping("/instance/{instanceId}")
    public ApiResponse<ReportVO> saveReport(@PathVariable Long instanceId,
                                             @Valid @RequestBody ReportSaveReq req) {
        Long userId = Long.valueOf(AuthContext.getUserId());
        return ApiResponse.ok(reportService.saveReport(instanceId, userId, req));
    }

    @PostMapping("/instance/{instanceId}/submit")
    public ApiResponse<ReportVO> submitReport(@PathVariable Long instanceId) {
        Long userId = Long.valueOf(AuthContext.getUserId());
        return ApiResponse.ok(reportService.submitReport(instanceId, userId));
    }

    @GetMapping("/my")
    public ApiResponse<List<ReportVO>> getMyReports() {
        Long userId = Long.valueOf(AuthContext.getUserId());
        return ApiResponse.ok(reportService.getMyReports(userId));
    }

    @GetMapping("/experiment/{experimentId}")
    public ApiResponse<PageResult<ReportVO>> getExperimentReports(
            @PathVariable Long experimentId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResponse.ok(reportService.getExperimentReports(experimentId, page, pageSize));
    }
}
