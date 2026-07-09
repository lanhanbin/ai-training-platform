package com.aitp.admin.repository;

import com.aitp.admin.entity.GpuNode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface GpuNodeRepository extends JpaRepository<GpuNode, Long> {

    Optional<GpuNode> findByNodeName(String nodeName);

    Optional<GpuNode> findByHostIp(String hostIp);

    List<GpuNode> findByStatus(String status);

    List<GpuNode> findByGpuVendor(String gpuVendor);

    @Query("SELECT n FROM GpuNode n WHERE n.status = 'ONLINE' AND n.lastHeartbeat < :threshold")
    List<GpuNode> findStaleNodes(@Param("threshold") LocalDateTime threshold);

    @Modifying
    @Query("UPDATE GpuNode n SET n.status = :status, n.lastHeartbeat = :heartbeat, n.updatedAt = CURRENT_TIMESTAMP WHERE n.id = :id")
    int updateHeartbeat(@Param("id") Long id, @Param("status") String status, @Param("heartbeat") LocalDateTime heartbeat);

    @Query("SELECT COUNT(n) FROM GpuNode n WHERE n.status = 'ONLINE'")
    long countOnline();

    @Query("SELECT n.gpuVendor, COUNT(n) FROM GpuNode n GROUP BY n.gpuVendor")
    List<Object[]> countByVendor();

    long countByStatus(String status);

    @Query(value = "SELECT COALESCE(SUM(utilization_pct) / COUNT(*), 0) FROM gpu_metrics m " +
            "JOIN gpu_nodes n ON m.node_id = n.id WHERE n.id = :nodeId " +
            "AND m.recorded_at > :since", nativeQuery = true)
    Double avgUtilization(@Param("nodeId") Long nodeId, @Param("since") LocalDateTime since);
}
