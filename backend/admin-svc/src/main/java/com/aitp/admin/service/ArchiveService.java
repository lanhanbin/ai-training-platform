package com.aitp.admin.service;

import com.aitp.admin.entity.ArchivePolicy;
import com.aitp.admin.entity.SemesterArchive;
import com.aitp.admin.repository.ArchivePolicyRepository;
import com.aitp.admin.repository.SemesterArchiveRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ArchiveService {

    private final SemesterArchiveRepository semesterArchiveRepository;
    private final ArchivePolicyRepository archivePolicyRepository;

    // ==================== 学期归档 ====================

    public Page<SemesterArchive> listArchives(Long semesterId, Pageable pageable) {
        if (semesterId != null) {
            return semesterArchiveRepository.findBySemesterId(semesterId, pageable);
        }
        return semesterArchiveRepository.findAll(pageable);
    }

    public Optional<SemesterArchive> getArchiveById(Long id) {
        return semesterArchiveRepository.findById(id);
    }

    public List<SemesterArchive> getArchivesByCourse(Long courseId) {
        return semesterArchiveRepository.findByCourseIdOrderByCreatedAtDesc(courseId);
    }

    @Transactional
    public SemesterArchive createArchive(SemesterArchive archive) {
        // 检查唯一约束
        semesterArchiveRepository
                .findBySemesterIdAndCourseIdAndClassId(
                        archive.getSemesterId(), archive.getCourseId(), archive.getClassId())
                .ifPresent(existing -> {
                    throw new IllegalArgumentException(
                            "该学期+课程+班级的归档已存在，不允许重复归档");
                });

        archive.setDataSizeMb(archive.getDataSizeMb() != null
                ? archive.getDataSizeMb() : BigDecimal.ZERO);
        log.info("创建学期归档: semesterId={}, courseId={}", archive.getSemesterId(), archive.getCourseId());
        return semesterArchiveRepository.save(archive);
    }

    @Transactional
    public SemesterArchive updateArchive(Long id, SemesterArchive update) {
        SemesterArchive archive = semesterArchiveRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("归档记录不存在: " + id));

        if (update.getArchiveData() != null) archive.setArchiveData(update.getArchiveData());
        if (update.getDataSizeMb() != null) archive.setDataSizeMb(update.getDataSizeMb());
        if (update.getStoragePath() != null) archive.setStoragePath(update.getStoragePath());

        return semesterArchiveRepository.save(archive);
    }

    @Transactional
    public void deleteArchive(Long id) {
        if (!semesterArchiveRepository.existsById(id)) {
            throw new NoSuchElementException("归档记录不存在: " + id);
        }
        semesterArchiveRepository.deleteById(id);
        log.info("删除归档记录: {}", id);
    }

    // ==================== 归档策略 ====================

    public List<ArchivePolicy> listPolicies() {
        return archivePolicyRepository.findAll();
    }

    public List<ArchivePolicy> getActivePolicies() {
        return archivePolicyRepository.findByIsActiveTrue();
    }

    public Optional<ArchivePolicy> getPolicyById(Long id) {
        return archivePolicyRepository.findById(id);
    }

    @Transactional
    public ArchivePolicy createPolicy(ArchivePolicy policy) {
        return archivePolicyRepository.save(policy);
    }

    @Transactional
    public ArchivePolicy updatePolicy(Long id, ArchivePolicy update) {
        ArchivePolicy policy = archivePolicyRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("归档策略不存在: " + id));

        if (update.getPolicyName() != null) policy.setPolicyName(update.getPolicyName());
        if (update.getTriggerEvent() != null) policy.setTriggerEvent(update.getTriggerEvent());
        if (update.getCronExpression() != null) policy.setCronExpression(update.getCronExpression());
        if (update.getRetentionDays() != null) policy.setRetentionDays(update.getRetentionDays());
        if (update.getStorageLocation() != null) policy.setStorageLocation(update.getStorageLocation());
        if (update.getIsActive() != null) policy.setIsActive(update.getIsActive());

        return archivePolicyRepository.save(policy);
    }

    @Transactional
    public void deletePolicy(Long id) {
        if (!archivePolicyRepository.existsById(id)) {
            throw new NoSuchElementException("归档策略不存在: " + id);
        }
        archivePolicyRepository.deleteById(id);
    }

    @Transactional
    public ArchivePolicy togglePolicyStatus(Long id) {
        ArchivePolicy policy = archivePolicyRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("归档策略不存在: " + id));

        policy.setIsActive(!policy.getIsActive());
        return archivePolicyRepository.save(policy);
    }
}
