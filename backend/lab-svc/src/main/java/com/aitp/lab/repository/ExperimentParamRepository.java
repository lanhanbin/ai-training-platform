package com.aitp.lab.repository;

import com.aitp.lab.entity.ExperimentParam;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ExperimentParamRepository extends JpaRepository<ExperimentParam, Long> {
    List<ExperimentParam> findByExperimentIdOrderBySortOrder(Long experimentId);
    void deleteByExperimentId(Long experimentId);
}
