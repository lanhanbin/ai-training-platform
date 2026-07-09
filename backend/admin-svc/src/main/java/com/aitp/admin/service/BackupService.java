package com.aitp.admin.service;

import com.aitp.admin.entity.BackupRecord;
import com.aitp.admin.repository.BackupRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class BackupService {

    private final BackupRecordRepository backupRecordRepository;

    // ==================== 查询 ====================

    public Page<BackupRecord> listBackups(Pageable pageable) {
        return backupRecordRepository.findAll(pageable);
    }

    public Page<BackupRecord> search(String backupType, String status, LocalDateTime startTime,
                                      LocalDateTime endTime, Pageable pageable) {
        return backupRecordRepository.search(backupType, status, startTime, endTime, pageable);
    }

    public Optional<BackupRecord> getById(Long id) {
        return backupRecordRepository.findById(id);
    }

    public List<BackupRecord> getRecentSuccessBackups() {
        return backupRecordRepository.findTop5ByStatusOrderByStartedAtDesc("SUCCESS");
    }

    // ==================== 创建备份记录 ====================

    @Transactional
    public BackupRecord createBackup(BackupRecord record) {
        log.info("创建备份记录: type={}, scope={}", record.getBackupType(), record.getBackupScope());
        return backupRecordRepository.save(record);
    }

    @Transactional
    public BackupRecord updateBackupStatus(Long id, String status, String errorMessage, String filePath,
                                            Double fileSizeMb) {
        BackupRecord record = backupRecordRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("备份记录不存在: " + id));

        if (status != null) record.setStatus(status);
        if (errorMessage != null) record.setErrorMessage(errorMessage);
        if (filePath != null) record.setFilePath(filePath);
        if (fileSizeMb != null) record.setFileSizeMb(java.math.BigDecimal.valueOf(fileSizeMb));
        if ("SUCCESS".equals(status) || "FAILED".equals(status)) {
            record.setCompletedAt(LocalDateTime.now());
        }

        return backupRecordRepository.save(record);
    }

    @Transactional
    public void deleteBackup(Long id) {
        if (!backupRecordRepository.existsById(id)) {
            throw new NoSuchElementException("备份记录不存在: " + id);
        }
        backupRecordRepository.deleteById(id);
    }

    // ==================== 统计 ====================

    public Map<String, Object> getBackupStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("successfulLast30Days", backupRecordRepository.countSuccessfulSince(LocalDateTime.now().minusDays(30)));
        stats.put("recentBackups", getRecentSuccessBackups());
        return stats;
    }
}
