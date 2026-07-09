package com.aitp.lab.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "gpu_image_mappings")
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class GpuImageMapping {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "base_image", nullable = false, length = 300)
    private String baseImage;

    @Column(name = "gpu_vendor", nullable = false, length = 50)
    private String gpuVendor;

    @Column(name = "vendor_image", nullable = false, length = 300)
    private String vendorImage;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() { createdAt = LocalDateTime.now(); }
}
