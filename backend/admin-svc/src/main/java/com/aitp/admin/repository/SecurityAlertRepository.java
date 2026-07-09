package com.aitp.admin.repository;

import com.aitp.admin.entity.SecurityAlert;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface SecurityAlertRepository extends JpaRepository<SecurityAlert, Long> {

    Page<SecurityAlert> findByIsHandledFalseOrderByCreatedAtDesc(Pageable pageable);

    Page<SecurityAlert> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Page<SecurityAlert> findBySeverityOrderByCreatedAtDesc(String severity, Pageable pageable);

    @Query("SELECT a FROM SecurityAlert a WHERE " +
           "(:userId IS NULL OR a.userId = :userId) AND " +
           "(:alertType IS NULL OR a.alertType = :alertType) AND " +
           "(:severity IS NULL OR a.severity = :severity) AND " +
           "(:isHandled IS NULL OR a.isHandled = :isHandled) AND " +
           "(:startTime IS NULL OR a.createdAt >= :startTime) AND " +
           "(:endTime IS NULL OR a.createdAt <= :endTime) " +
           "ORDER BY a.createdAt DESC")
    Page<SecurityAlert> search(@Param("userId") Long userId,
                               @Param("alertType") String alertType,
                               @Param("severity") String severity,
                               @Param("isHandled") Boolean isHandled,
                               @Param("startTime") LocalDateTime startTime,
                               @Param("endTime") LocalDateTime endTime,
                               Pageable pageable);

    @Query("SELECT a.severity, COUNT(a) FROM SecurityAlert a WHERE a.isHandled = false GROUP BY a.severity")
    List<Object[]> countUnhandledBySeverity();

    long countByIsHandledFalse();
}
