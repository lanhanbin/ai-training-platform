package com.aitp.admin.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "gpu_nodes")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GpuNode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "node_name", length = 100, unique = true, nullable = false)
    private String nodeName;

    @Column(name = "host_ip", length = 50, nullable = false)
    private String hostIp;

    @Column(name = "gpu_vendor", length = 30, nullable = false)
    private String gpuVendor; // NVIDIA / ASCEND / BIREN / CAMBRICON

    @Column(name = "gpu_model", length = 50, nullable = false)
    private String gpuModel;

    @Column(name = "gpu_count", nullable = false)
    private Integer gpuCount;

    @Column(name = "total_memory_gb", precision = 8, scale = 2, nullable = false)
    private BigDecimal totalMemoryGb;

    @Column(name = "driver_version", length = 50)
    private String driverVersion;

    @Column(name = "cuda_version", length = 50)
    private String cudaVersion;

    @Column(length = 20)
    @Builder.Default
    private String status = "OFFLINE"; // ONLINE / OFFLINE / MAINTENANCE / ERROR

    @Column(length = 100)
    private String rackLocation;

    @Column(name = "last_heartbeat")
    private LocalDateTime lastHeartbeat;

    @Column(updatable = false)
    private LocalDateTime createdAt;

    @Column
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
