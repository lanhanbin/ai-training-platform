package com.aitp.admin.repository;

import com.aitp.admin.entity.ArchivePolicy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ArchivePolicyRepository extends JpaRepository<ArchivePolicy, Long> {

    List<ArchivePolicy> findByIsActiveTrue();

    List<ArchivePolicy> findByTriggerEvent(String triggerEvent);
}
