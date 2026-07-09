package com.aitp.admin.repository;

import com.aitp.admin.entity.BackupRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface BackupRecordRepository extends JpaRepository<BackupRecord, Long> {

    Page<BackupRecord> findByBackupTypeOrderByStartedAtDesc(String backupType, Pageable pageable);

    Page<BackupRecord> findByStatusOrderByStartedAtDesc(String status, Pageable pageable);

    @Query("SELECT b FROM BackupRecord b WHERE " +
           "(:backupType IS NULL OR b.backupType = :backupType) AND " +
           "(:status IS NULL OR b.status = :status) AND " +
           "(:startTime IS NULL OR b.startedAt >= :startTime) AND " +
           "(:endTime IS NULL OR b.startedAt <= :endTime) " +
           "ORDER BY b.startedAt DESC")
    Page<BackupRecord> search(@Param("backupType") String backupType,
                              @Param("status") String status,
                              @Param("startTime") LocalDateTime startTime,
                              @Param("endTime") LocalDateTime endTime,
                              Pageable pageable);

    @Query("SELECT COUNT(b) FROM BackupRecord b WHERE b.status = 'SUCCESS' AND b.startedAt >= :since")
    long countSuccessfulSince(@Param("since") LocalDateTime since);

    List<BackupRecord> findTop5ByStatusOrderByStartedAtDesc(String status);
}
