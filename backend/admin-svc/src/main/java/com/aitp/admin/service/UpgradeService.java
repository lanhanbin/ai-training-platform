package com.aitp.admin.service;

import com.aitp.admin.entity.SystemUpgrade;
import com.aitp.admin.repository.SystemUpgradeRepository;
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
public class UpgradeService {

    private final SystemUpgradeRepository systemUpgradeRepository;

    // ==================== 查询 ====================

    public Page<SystemUpgrade> listUpgrades(Pageable pageable) {
        return systemUpgradeRepository.findAll(pageable);
    }

    public Optional<SystemUpgrade> getById(Long id) {
        return systemUpgradeRepository.findById(id);
    }

    public List<SystemUpgrade> getRecentUpgrades() {
        return systemUpgradeRepository.findTop5ByOrderByCreatedAtDesc();
    }

    public List<SystemUpgrade> getMajorUpgrades() {
        return systemUpgradeRepository.findByIsMajorTrueOrderByCreatedAtDesc();
    }

    // ==================== 创建 ====================

    @Transactional
    public SystemUpgrade createUpgrade(SystemUpgrade upgrade) {
        log.info("创建系统升级记录: {} -> {}", upgrade.getFromVersion(), upgrade.getToVersion());
        return systemUpgradeRepository.save(upgrade);
    }

    // ==================== 状态变更 ====================

    @Transactional
    public SystemUpgrade startUpgrade(Long id) {
        SystemUpgrade upgrade = systemUpgradeRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("升级记录不存在: " + id));

        if ("RUNNING".equals(upgrade.getStatus())) {
            throw new IllegalStateException("升级已在运行中");
        }
        upgrade.setStatus("RUNNING");
        upgrade.setCreatedAt(LocalDateTime.now());
        return systemUpgradeRepository.save(upgrade);
    }

    @Transactional
    public SystemUpgrade completeUpgrade(Long id, Integer durationMinutes) {
        SystemUpgrade upgrade = systemUpgradeRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("升级记录不存在: " + id));

        upgrade.setStatus("SUCCESS");
        upgrade.setDurationMinutes(durationMinutes);
        upgrade.setCompletedAt(LocalDateTime.now());
        log.info("系统升级完成: {} -> {}", upgrade.getFromVersion(), upgrade.getToVersion());
        return systemUpgradeRepository.save(upgrade);
    }

    @Transactional
    public SystemUpgrade rollbackUpgrade(Long id) {
        SystemUpgrade upgrade = systemUpgradeRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("升级记录不存在: " + id));

        if (!"RUNNING".equals(upgrade.getStatus())) {
            throw new IllegalStateException("只有运行中的升级才能回滚");
        }

        upgrade.setStatus("ROLLED_BACK");
        upgrade.setRollbackTo(upgrade.getFromVersion());
        upgrade.setCompletedAt(LocalDateTime.now());
        log.warn("系统升级已回滚: {} -> {} (回滚到 {})", upgrade.getFromVersion(), upgrade.getToVersion(), upgrade.getFromVersion());
        return systemUpgradeRepository.save(upgrade);
    }

    @Transactional
    public void deleteUpgrade(Long id) {
        if (!systemUpgradeRepository.existsById(id)) {
            throw new NoSuchElementException("升级记录不存在: " + id);
        }
        systemUpgradeRepository.deleteById(id);
    }
}
