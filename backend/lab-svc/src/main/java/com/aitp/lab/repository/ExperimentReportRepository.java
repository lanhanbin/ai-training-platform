package com.aitp.lab.repository;

import com.aitp.lab.entity.ExperimentReport;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ExperimentReportRepository extends JpaRepository<ExperimentReport, Long> {
    Optional<ExperimentReport> findByInstanceId(Long instanceId);
    List<ExperimentReport> findByUserId(Long userId);
    List<ExperimentReport> findByExperimentId(Long experimentId);

    Page<ExperimentReport> findByExperimentId(Long experimentId, Pageable pageable);
}
