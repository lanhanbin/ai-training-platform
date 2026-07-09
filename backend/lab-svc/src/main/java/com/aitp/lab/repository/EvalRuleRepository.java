package com.aitp.lab.repository;

import com.aitp.lab.entity.EvalRule;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface EvalRuleRepository extends JpaRepository<EvalRule, Long> {
    List<EvalRule> findByExperimentIdOrderBySortOrder(Long experimentId);
    void deleteByExperimentId(Long experimentId);
}
