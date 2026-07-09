package com.aitp.lab.repository;

import com.aitp.lab.entity.SectionExperiment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SectionExperimentRepository extends JpaRepository<SectionExperiment, Long> {
    List<SectionExperiment> findBySectionId(Long sectionId);
    List<SectionExperiment> findByExperimentId(Long experimentId);
    void deleteByExperimentIdAndSectionId(Long experimentId, Long sectionId);
    void deleteByExperimentId(Long experimentId);
}
