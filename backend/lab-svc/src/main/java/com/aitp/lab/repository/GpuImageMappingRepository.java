package com.aitp.lab.repository;

import com.aitp.lab.entity.GpuImageMapping;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface GpuImageMappingRepository extends JpaRepository<GpuImageMapping, Long> {
    Optional<GpuImageMapping> findByBaseImageAndGpuVendor(String baseImage, String gpuVendor);
    List<GpuImageMapping> findByBaseImage(String baseImage);
    List<GpuImageMapping> findByGpuVendor(String gpuVendor);
}
