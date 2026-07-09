package com.aitp.admin.repository;

import com.aitp.admin.entity.GpuFailure;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GpuFailureRepository extends JpaRepository<GpuFailure, Long> {

    List<GpuFailure> findByNodeIdOrderByCreatedAtDesc(Long nodeId);

    List<GpuFailure> findByResolvedFalseOrderByCreatedAtDesc();

    long countByNodeIdAndResolvedFalse(Long nodeId);

    List<GpuFailure> findByNodeIdAndResolvedFalse(Long nodeId);
}
