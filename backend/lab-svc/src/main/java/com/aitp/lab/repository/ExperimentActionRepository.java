package com.aitp.lab.repository;

import com.aitp.lab.entity.ExperimentAction;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ExperimentActionRepository extends JpaRepository<ExperimentAction, Long> {
    List<ExperimentAction> findByInstanceIdOrderByTimestampDesc(Long instanceId);
}
