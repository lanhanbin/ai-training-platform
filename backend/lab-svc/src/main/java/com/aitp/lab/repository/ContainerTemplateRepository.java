package com.aitp.lab.repository;

import com.aitp.lab.entity.ContainerTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ContainerTemplateRepository extends JpaRepository<ContainerTemplate, Long> {
    Optional<ContainerTemplate> findByTemplateName(String templateName);
    List<ContainerTemplate> findByGpuVendor(String gpuVendor);
}
