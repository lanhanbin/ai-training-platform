package com.aitp.lab.dto;

import lombok.*;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class LabDTO {

    // ==================== Experiment ====================
    @Data @NoArgsConstructor @AllArgsConstructor
    public static class ExperimentCreateReq {
        @NotBlank String title;
        String description;
        @NotBlank String module;
        @NotBlank String labType;
        String difficulty = "BEGINNER";
        Integer estimatedMinutes = 90;
        String experimentImage;
        String guideContent;
        Map<String, Object> defaultParams;
        Boolean gpuRequired = false;
        Integer gpuMemoryMb = 0;
        Double cpuCores = 1.0;
        Integer memoryMb = 512;
        Integer storageMb = 1024;
        Integer timeoutSeconds = 7200;
        Integer maxRetries = 0;
        List<Long> sectionIds; // 关联的课程节ID
    }

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class ExperimentUpdateReq {
        String title;
        String description;
        String difficulty;
        Integer estimatedMinutes;
        String experimentImage;
        String guideContent;
        Map<String, Object> defaultParams;
        Boolean gpuRequired;
        Integer gpuMemoryMb;
        Double cpuCores;
        Integer memoryMb;
        Integer storageMb;
        Integer timeoutSeconds;
        Integer maxRetries;
    }

    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class ExperimentVO {
        Long id;
        String title;
        String description;
        String module;
        String labType;
        String difficulty;
        Integer estimatedMinutes;
        String experimentImage;
        String guideContent;
        Map<String, Object> defaultParams;
        Boolean gpuRequired;
        Integer gpuMemoryMb;
        Double cpuCores;
        Integer memoryMb;
        Integer storageMb;
        Integer timeoutSeconds;
        Integer maxRetries;
        Short status;
        List<ParamVO> params;
        List<EvalRuleVO> evalRules;
        ReportTemplateVO reportTemplate;
        LocalDateTime createdAt;
        LocalDateTime updatedAt;
    }

    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class ParamVO {
        Long id;
        String paramKey;
        String paramLabel;
        String paramType;
        String defaultValue;
        String minValue;
        String maxValue;
        String step;
        String options;
        String unit;
        String description;
        Integer sortOrder;
    }

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class ParamCreateReq {
        @NotBlank String paramKey;
        @NotBlank String paramLabel;
        @NotBlank String paramType;
        String defaultValue;
        String minValue;
        String maxValue;
        String step;
        String options;
        String unit;
        String description;
        Integer sortOrder = 0;
    }

    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class EvalRuleVO {
        Long id;
        String ruleName;
        String ruleType;
        Double weight;
        Map<String, Object> config;
        Integer sortOrder;
    }

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class EvalRuleCreateReq {
        @NotBlank String ruleName;
        @NotBlank String ruleType;
        @NotNull Double weight;
        @NotNull Map<String, Object> config;
        Integer sortOrder = 0;
    }

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class ReportTemplateVO {
        Long id;
        String title;
        String templateText;
        String[] requiredSections;
    }

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class ReportTemplateSaveReq {
        String title;
        @NotBlank String templateText;
        String[] requiredSections;
    }

    // ==================== Experiment Instance ====================
    @Data @NoArgsConstructor @AllArgsConstructor
    public static class InstanceStartReq {
        @NotNull Long courseId;
        Long sectionId;
        Map<String, Object> params;
    }

    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class InstanceVO {
        Long id;
        Long experimentId;
        String experimentTitle;
        Long userId;
        Long courseId;
        Long sectionId;
        String status;
        String containerId;
        String containerIp;
        Integer containerPort;
        String accessUrl;
        String gpuNode;
        String gpuVendor;
        Map<String, Object> currentParams;
        LocalDateTime startedAt;
        LocalDateTime completedAt;
        Integer timeSpent;
        Integer retryCount;
        Double score;
        String aiFeedback;
        LocalDateTime createdAt;
    }

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class ActionLogReq {
        @NotBlank String actionType;
        String actionData;
    }

    // ==================== Experiment Report ====================
    @Data @NoArgsConstructor @AllArgsConstructor
    public static class ReportSaveReq {
        @NotBlank String content;
        List<String> screenshotUrls;
        List<String> attachmentUrls;
    }

    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class ReportVO {
        Long id;
        Long instanceId;
        Long experimentId;
        String experimentTitle;
        Long userId;
        String content;
        List<String> screenshotUrls;
        List<String> attachmentUrls;
        Integer wordCount;
        String status;
        LocalDateTime submittedAt;
        LocalDateTime createdAt;
    }

    // ==================== Dataset ====================
    @Data @NoArgsConstructor @AllArgsConstructor
    public static class DatasetCreateReq {
        @NotBlank String name;
        String description;
        @NotBlank String datasetType;
        @NotBlank String storagePath;
        Long experimentId;
        String visibility = "COURSE";
        List<String> tags;
    }

    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class DatasetVO {
        Long id;
        String name;
        String description;
        String datasetType;
        String storagePath;
        Integer fileCount;
        Double totalSizeMb;
        Long uploaderId;
        Long experimentId;
        String visibility;
        List<String> tags;
        Short status;
        LocalDateTime createdAt;
    }

    // ==================== Page ====================
    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class PageResult<T> {
        List<T> items;
        long total;
        int page;
        int pageSize;
    }
}
