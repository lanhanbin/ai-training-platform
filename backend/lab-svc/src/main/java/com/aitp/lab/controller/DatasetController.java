package com.aitp.lab.controller;

import com.aitp.lab.dto.LabDTO.*;
import com.aitp.lab.service.DatasetService;
import com.aitp.shared.dto.ApiResponse;
import com.aitp.shared.security.annotation.RequirePermission;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/labs/datasets")
@RequiredArgsConstructor
public class DatasetController {

    private final DatasetService datasetService;

    @GetMapping
    public ApiResponse<PageResult<DatasetVO>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String datasetType,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResponse.ok(datasetService.searchAvailable(keyword, datasetType, page, pageSize));
    }

    @GetMapping("/experiment/{experimentId}")
    public ApiResponse<List<DatasetVO>> getByExperiment(@PathVariable Long experimentId) {
        return ApiResponse.ok(datasetService.getByExperiment(experimentId));
    }

    @GetMapping("/{id}")
    public ApiResponse<DatasetVO> getDetail(@PathVariable Long id) {
        return ApiResponse.ok(datasetService.getDetail(id));
    }

    @PostMapping
    @RequirePermission("lab:dataset")
    public ApiResponse<DatasetVO> create(@Valid @RequestBody DatasetCreateReq req) {
        return ApiResponse.ok(datasetService.create(req));
    }

    @DeleteMapping("/{id}")
    @RequirePermission("lab:dataset")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        datasetService.delete(id);
        return ApiResponse.ok();
    }
}
