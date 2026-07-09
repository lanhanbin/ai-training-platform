package com.aitp.lab.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.LocalDateTime;
import java.util.Map;

@Entity
@Table(name = "container_templates")
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class ContainerTemplate {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "template_name", nullable = false, length = 100)
    private String templateName;

    @Column(name = "docker_image", nullable = false, length = 300)
    private String dockerImage;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "gpu_vendor", length = 50)
    private String gpuVendor;

    @Column(name = "cpu_cores", precision = 3, scale = 1)
    @Builder.Default
    private Double cpuCores = 1.0;

    @Column(name = "memory_mb")
    @Builder.Default
    private Integer memoryMb = 512;

    @Column(name = "gpu_memory_mb")
    @Builder.Default
    private Integer gpuMemoryMb = 0;

    @Column(name = "storage_mb")
    @Builder.Default
    private Integer storageMb = 1024;

    @Column(name = "env_vars", columnDefinition = "JSONB DEFAULT '{}'")
    @JdbcTypeCode(SqlTypes.JSON)
    @Builder.Default
    private Map<String, Object> envVars = Map.of();

    @Column(name = "mount_paths", columnDefinition = "JSONB DEFAULT '[]'")
    @JdbcTypeCode(SqlTypes.JSON)
    @Builder.Default
    private String[] mountPaths = new String[0];

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() { createdAt = LocalDateTime.now(); }
}
