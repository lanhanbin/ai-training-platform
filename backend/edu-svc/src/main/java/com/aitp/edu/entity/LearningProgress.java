package com.aitp.edu.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "learning_progress")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LearningProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", length = 36, nullable = false)
    private String userId;

    @Column(name = "course_id", nullable = false)
    private Long courseId;

    @Column(name = "class_id")
    private Long classId;

    @Column(name = "total_sections")
    @Builder.Default
    private Integer totalSections = 0;

    @Column(name = "completed_sections")
    @Builder.Default
    private Integer completedSections = 0;

    @Column(name = "total_labs")
    @Builder.Default
    private Integer totalLabs = 0;

    @Column(name = "completed_labs")
    @Builder.Default
    private Integer completedLabs = 0;

    @Column(name = "progress_pct", precision = 5, scale = 2)
    @Builder.Default
    private Double progressPct = 0.0;

    @Column(name = "total_score", precision = 8, scale = 2)
    private Double totalScore;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "last_access_at")
    private LocalDateTime lastAccessAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        updatedAt = LocalDateTime.now();
        if (startedAt == null) startedAt = LocalDateTime.now();
        if (lastAccessAt == null) lastAccessAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
