package com.aitp.admin.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "gpu_failures")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GpuFailure {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "node_id", nullable = false)
    private Long nodeId;

    @Column(name = "gpu_index")
    private Integer gpuIndex;

    @Column(name = "failure_type", length = 50, nullable = false)
    private String failureType; // HARDWARE_ERROR / THERMAL / MEMORY_ECC / DRIVER_CRASH

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "affected_containers", columnDefinition = "jsonb")
    private String affectedContainers;

    @Builder.Default
    @Column(name = "auto_migrated")
    private Boolean autoMigrated = false;

    @Column(name = "migration_target_node")
    private Long migrationTargetNode;

    @Builder.Default
    @Column
    private Boolean resolved = false;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
