package com.aitp.lab.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.LocalDateTime;
import java.util.Map;

@Entity
@Table(name = "experiments")
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class Experiment {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, length = 50)
    private String module;   // AI_COGNITION / DATA_PYTHON / ML_INTRO / DL_INTRO / AIGC_LLM / AI_PLUS_X

    @Column(name = "lab_type", nullable = false, length = 20)
    private String labType;  // ZERO_CODE / LOW_CODE

    @Column(length = 20)
    @Builder.Default
    private String difficulty = "BEGINNER";

    @Column(name = "estimated_minutes")
    @Builder.Default
    private Integer estimatedMinutes = 90;

    @Column(name = "experiment_image", length = 200)
    private String experimentImage;

    @Column(name = "guide_content", columnDefinition = "TEXT")
    private String guideContent;

    @Column(name = "default_params", columnDefinition = "JSONB DEFAULT '{}'")
    @JdbcTypeCode(SqlTypes.JSON)
    @Builder.Default
    private Map<String, Object> defaultParams = Map.of();

    @Column(name = "gpu_required")
    @Builder.Default
    private Boolean gpuRequired = false;

    @Column(name = "gpu_memory_mb")
    @Builder.Default
    private Integer gpuMemoryMb = 0;

    @Column(name = "cpu_cores", precision = 3, scale = 1)
    @Builder.Default
    private Double cpuCores = 1.0;

    @Column(name = "memory_mb")
    @Builder.Default
    private Integer memoryMb = 512;

    @Column(name = "storage_mb")
    @Builder.Default
    private Integer storageMb = 1024;

    @Column(name = "timeout_seconds")
    @Builder.Default
    private Integer timeoutSeconds = 7200;

    @Column(name = "max_retries")
    @Builder.Default
    private Integer maxRetries = 0;

    @Builder.Default
    private Short status = 1;  // 0=disabled, 1=active

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
