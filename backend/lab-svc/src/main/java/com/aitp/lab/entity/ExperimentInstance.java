package com.aitp.lab.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.LocalDateTime;
import java.util.Map;

@Entity
@Table(name = "experiment_instances")
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class ExperimentInstance {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "experiment_id", nullable = false)
    private Long experimentId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "class_id")
    private Long classId;

    @Column(name = "course_id", nullable = false)
    private Long courseId;

    @Column(name = "section_id")
    private Long sectionId;

    @Column(length = 20)
    @Builder.Default
    private String status = "NOT_STARTED";

    @Column(name = "container_id", length = 100)
    private String containerId;

    @Column(name = "container_ip", length = 50)
    private String containerIp;

    @Column(name = "container_port")
    private Integer containerPort;

    @Column(name = "gpu_node", length = 100)
    private String gpuNode;

    @Column(name = "gpu_vendor", length = 50)
    private String gpuVendor;

    @Column(name = "current_params", columnDefinition = "JSONB DEFAULT '{}'")
    @JdbcTypeCode(SqlTypes.JSON)
    @Builder.Default
    private Map<String, Object> currentParams = Map.of();

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "time_spent")
    @Builder.Default
    private Integer timeSpent = 0;

    @Column(name = "retry_count")
    @Builder.Default
    private Integer retryCount = 0;

    @Column(precision = 5, scale = 1)
    private Double score;

    @Column(name = "ai_feedback", columnDefinition = "TEXT")
    private String aiFeedback;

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
