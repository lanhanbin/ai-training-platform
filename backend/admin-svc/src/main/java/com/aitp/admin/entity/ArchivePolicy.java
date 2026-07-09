package com.aitp.admin.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "archive_policies")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArchivePolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_name", nullable = false, length = 100)
    private String policyName;

    @Column(name = "trigger_event", nullable = false, length = 30)
    private String triggerEvent; // SEMESTER_END / MANUAL / SCHEDULED

    @Column(name = "cron_expression", length = 100)
    private String cronExpression;

    @Column(name = "retention_days")
    @Builder.Default
    private Integer retentionDays = 365;

    @Column(name = "storage_location", length = 300)
    private String storageLocation;

    @Column(name = "is_active")
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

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
