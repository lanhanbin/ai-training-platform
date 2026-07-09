package com.aitp.lab.repository;

import com.aitp.lab.entity.ReportTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ReportTemplateRepository extends JpaRepository<ReportTemplate, Long> {
    Optional<ReportTemplate> findByExperimentId(Long experimentId);
    void deleteByExperimentId(Long experimentId);
}
