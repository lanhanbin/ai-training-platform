package com.aitp.admin.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "system_upgrades")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemUpgrade {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "from_version", nullable = false, length = 30)
    private String fromVersion;

    @Column(name = "to_version", nullable = false, length = 30)
    private String toVersion;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(columnDefinition = "jsonb")
    @Builder.Default
    private String changelog = "[]";

    @Column(name = "is_major")
    @Builder.Default
    private Boolean isMajor = false;

    @Column(name = "executed_by")
    private Long executedBy;

    @Column(name = "duration_minutes")
    private Integer durationMinutes;

    @Column(length = 20)
    @Builder.Default
    private String status = "PENDING"; // PENDING / RUNNING / SUCCESS / ROLLED_BACK

    @Column(name = "rollback_to", length = 30)
    private String rollbackTo;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
