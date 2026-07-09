package com.aitp.admin.repository;

import com.aitp.admin.entity.SystemUpgrade;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SystemUpgradeRepository extends JpaRepository<SystemUpgrade, Long> {

    Page<SystemUpgrade> findByStatusOrderByCreatedAtDesc(String status, Pageable pageable);

    List<SystemUpgrade> findTop5ByOrderByCreatedAtDesc();

    Optional<SystemUpgrade> findTopByStatusOrderByCreatedAtDesc(String status);

    List<SystemUpgrade> findByIsMajorTrueOrderByCreatedAtDesc();
}
