package com.aitp.lab.repository;

import com.aitp.lab.entity.ExperimentInstance;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface ExperimentInstanceRepository extends JpaRepository<ExperimentInstance, Long> {

    List<ExperimentInstance> findByUserId(Long userId);

    Page<ExperimentInstance> findByUserId(Long userId, Pageable pageable);

    List<ExperimentInstance> findByUserIdAndExperimentId(Long userId, Long experimentId);

    Optional<ExperimentInstance> findByUserIdAndExperimentIdAndStatusIn(
            Long userId, Long experimentId, List<String> statuses);

    List<ExperimentInstance> findByExperimentId(Long experimentId);

    List<ExperimentInstance> findByUserIdAndCourseId(Long userId, Long courseId);

    @Query("SELECT ei FROM ExperimentInstance ei WHERE ei.userId = :userId AND ei.status = :status")
    List<ExperimentInstance> findRunningByUser(@Param("userId") Long userId, @Param("status") String status);

    @Query("SELECT COUNT(ei) FROM ExperimentInstance ei WHERE ei.userId = :userId AND ei.experimentId = :experimentId")
    int countByUserAndExperiment(@Param("userId") Long userId, @Param("experimentId") Long experimentId);
}
