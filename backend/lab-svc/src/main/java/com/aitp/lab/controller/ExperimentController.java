package com.aitp.lab.controller;

import com.aitp.lab.dto.LabDTO.*;
import com.aitp.lab.service.ExperimentService;
import com.aitp.shared.dto.ApiResponse;
import com.aitp.shared.security.AuthContext;
import com.aitp.shared.security.annotation.RequirePermission;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/labs/experiments")
@RequiredArgsConstructor
public class ExperimentController {

    private final ExperimentService experimentService;

    @GetMapping
    public ApiResponse<PageResult<ExperimentVO>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String labType,
            @RequestParam(required = false) String difficulty,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResponse.ok(experimentService.search(keyword, module, labType, difficulty, page, pageSize));
    }

    @GetMapping("/section/{sectionId}")
    public ApiResponse<List<ExperimentVO>> getBySection(@PathVariable Long sectionId) {
        return ApiResponse.ok(experimentService.findBySection(sectionId));
    }

    @GetMapping("/{id}")
    public ApiResponse<ExperimentVO> getDetail(@PathVariable Long id) {
        return ApiResponse.ok(experimentService.getDetail(id));
    }

    @PostMapping
    @RequirePermission("lab:manage")
    public ApiResponse<ExperimentVO> create(@Valid @RequestBody ExperimentCreateReq req) {
        return ApiResponse.ok(experimentService.create(req));
    }

    @PutMapping("/{id}")
    @RequirePermission("lab:manage")
    public ApiResponse<ExperimentVO> update(@PathVariable Long id,
                                             @RequestBody ExperimentUpdateReq req) {
        return ApiResponse.ok(experimentService.update(id, req));
    }

    @DeleteMapping("/{id}")
    @RequirePermission("lab:manage")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        experimentService.delete(id);
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/enable")
    @RequirePermission("lab:manage")
    public ApiResponse<Void> enable(@PathVariable Long id) {
        experimentService.enable(id);
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/disable")
    @RequirePermission("lab:manage")
    public ApiResponse<Void> disable(@PathVariable Long id) {
        experimentService.disable(id);
        return ApiResponse.ok();
    }

    // ==================== Params ====================

    @GetMapping("/{experimentId}/params")
    public ApiResponse<List<ParamVO>> getParams(@PathVariable Long experimentId) {
        return ApiResponse.ok(experimentService.getParams(experimentId));
    }

    @PostMapping("/{experimentId}/params")
    @RequirePermission("lab:manage")
    public ApiResponse<ParamVO> addParam(@PathVariable Long experimentId,
                                          @Valid @RequestBody ParamCreateReq req) {
        return ApiResponse.ok(experimentService.addParam(experimentId, req));
    }

    @DeleteMapping("/{experimentId}/params/{paramId}")
    @RequirePermission("lab:manage")
    public ApiResponse<Void> deleteParam(@PathVariable Long experimentId,
                                          @PathVariable Long paramId) {
        experimentService.deleteParam(experimentId, paramId);
        return ApiResponse.ok();
    }

    // ==================== Eval Rules ====================

    @GetMapping("/{experimentId}/eval-rules")
    public ApiResponse<List<EvalRuleVO>> getEvalRules(@PathVariable Long experimentId) {
        return ApiResponse.ok(experimentService.getEvalRules(experimentId));
    }

    @PostMapping("/{experimentId}/eval-rules")
    @RequirePermission("lab:manage")
    public ApiResponse<EvalRuleVO> addEvalRule(@PathVariable Long experimentId,
                                                @Valid @RequestBody EvalRuleCreateReq req) {
        return ApiResponse.ok(experimentService.addEvalRule(experimentId, req));
    }

    @DeleteMapping("/{experimentId}/eval-rules/{ruleId}")
    @RequirePermission("lab:manage")
    public ApiResponse<Void> deleteEvalRule(@PathVariable Long experimentId,
                                             @PathVariable Long ruleId) {
        experimentService.deleteEvalRule(experimentId, ruleId);
        return ApiResponse.ok();
    }

    // ==================== Report Template ====================

    @GetMapping("/{experimentId}/report-template")
    public ApiResponse<ReportTemplateVO> getReportTemplate(@PathVariable Long experimentId) {
        return ApiResponse.ok(experimentService.getReportTemplate(experimentId));
    }

    @PutMapping("/{experimentId}/report-template")
    @RequirePermission("lab:manage")
    public ApiResponse<ReportTemplateVO> saveReportTemplate(@PathVariable Long experimentId,
                                                             @Valid @RequestBody ReportTemplateSaveReq req) {
        return ApiResponse.ok(experimentService.saveReportTemplate(experimentId, req));
    }
}
