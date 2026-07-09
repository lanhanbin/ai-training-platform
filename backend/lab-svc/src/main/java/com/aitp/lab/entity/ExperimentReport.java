package com.aitp.lab.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "experiment_reports")
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class ExperimentReport {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "instance_id", nullable = false)
    private Long instanceId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "experiment_id", nullable = false)
    private Long experimentId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "screenshot_urls", columnDefinition = "JSONB DEFAULT '[]'")
    @JdbcTypeCode(SqlTypes.JSON)
    @Builder.Default
    private List<String> screenshotUrls = List.of();

    @Column(name = "attachment_urls", columnDefinition = "JSONB DEFAULT '[]'")
    @JdbcTypeCode(SqlTypes.JSON)
    @Builder.Default
    private List<String> attachmentUrls = List.of();

    @Column(name = "word_count")
    @Builder.Default
    private Integer wordCount = 0;

    @Column(length = 20)
    @Builder.Default
    private String status = "DRAFT"; // DRAFT / SUBMITTED / GRADED

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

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
    protected void onUpdate() { updatedAt = LocalDateTime.now(); }
}
