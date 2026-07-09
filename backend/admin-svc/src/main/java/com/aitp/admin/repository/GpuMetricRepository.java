package com.aitp.admin.repository;

import com.aitp.admin.entity.GpuMetric;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface GpuMetricRepository extends JpaRepository<GpuMetric, Long> {

    List<GpuMetric> findByNodeIdOrderByRecordedAtDesc(Long nodeId);

    @Query("SELECT m FROM GpuMetric m WHERE m.nodeId = :nodeId AND m.recordedAt > :since ORDER BY m.recordedAt DESC")
    List<GpuMetric> findRecentByNodeId(@Param("nodeId") Long nodeId, @Param("since") LocalDateTime since);

    @Query("SELECT m FROM GpuMetric m WHERE m.nodeId = :nodeId AND m.gpuIndex = :gpuIndex " +
            "ORDER BY m.recordedAt DESC LIMIT 1")
    List<GpuMetric> findLatestByNodeAndIndex(@Param("nodeId") Long nodeId, @Param("gpuIndex") Integer gpuIndex);

    @Query("DELETE FROM GpuMetric m WHERE m.recordedAt < :before")
    void deleteOlderThan(@Param("before") LocalDateTime before);

    @Query(value = "SELECT m.* FROM gpu_metrics m WHERE m.node_id = :nodeId " +
            "AND m.recorded_at = (SELECT MAX(m2.recorded_at) FROM gpu_metrics m2 WHERE m2.node_id = m.node_id AND m2.gpu_index = m.gpu_index) " +
            "ORDER BY m.gpu_index", nativeQuery = true)
    List<GpuMetric> findLatestByNode(@Param("nodeId") Long nodeId);
}
