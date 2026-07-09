package com.aitp.admin.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "gpu_metrics")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GpuMetric {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "node_id", nullable = false)
    private Long nodeId;

    @Column(name = "gpu_index", nullable = false)
    private Integer gpuIndex;

    @Column(name = "utilization_pct", precision = 5, scale = 2)
    private BigDecimal utilizationPct;

    @Column(name = "memory_used_mb", precision = 10, scale = 2)
    private BigDecimal memoryUsedMb;

    @Column(name = "memory_total_mb", precision = 10, scale = 2)
    private BigDecimal memoryTotalMb;

    @Column(name = "temperature_c", precision = 5, scale = 1)
    private BigDecimal temperatureC;

    @Column(name = "power_watt", precision = 8, scale = 2)
    private BigDecimal powerWatt;

    @Column(name = "processes_count")
    @Builder.Default
    private Integer processesCount = 0;

    @Column(name = "error_count")
    @Builder.Default
    private Integer errorCount = 0;

    @Column(name = "recorded_at")
    @Builder.Default
    private LocalDateTime recordedAt = LocalDateTime.now();
}
