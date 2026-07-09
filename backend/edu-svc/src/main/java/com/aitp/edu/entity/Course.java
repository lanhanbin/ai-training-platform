package com.aitp.edu.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "courses")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Course {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 200, nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "cover_url", length = 500)
    private String coverUrl;

    @Column(name = "creator_id", length = 36, nullable = false)
    private String creatorId;

    @Column(name = "institution_id")
    private Long institutionId;

    @Column(name = "course_type", length = 20)
    @Builder.Default
    private String courseType = "PUBLIC";

    @Column(name = "ai_x_direction", length = 50)
    private String aiXDirection;

    @Column(length = 20)
    @Builder.Default
    private String difficulty = "BEGINNER";

    @Column(name = "total_hours")
    @Builder.Default
    private Integer totalHours = 0;

    @Column(name = "theory_hours")
    @Builder.Default
    private Integer theoryHours = 0;

    @Column(name = "lab_hours")
    @Builder.Default
    private Integer labHours = 0;

    @Column(length = 20)
    @Builder.Default
    private String status = "DRAFT";

    @Column
    @Builder.Default
    private Integer version = 1;

    @Column(name = "copy_from_id")
    private Long copyFromId;

    @Column(columnDefinition = "jsonb")
    @Builder.Default
    private String tags = "[]";

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // ---- 关联（非持久化，仅用于查询组装） ----
    @Transient
    private String creatorName;

    @Transient
    private Integer chapterCount;

    @Transient
    private Integer studentCount;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
