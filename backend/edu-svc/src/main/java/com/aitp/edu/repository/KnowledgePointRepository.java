package com.aitp.edu.repository;

import com.aitp.edu.entity.KnowledgePoint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface KnowledgePointRepository extends JpaRepository<KnowledgePoint, Long> {

    List<KnowledgePoint> findBySectionIdOrderBySortOrderAsc(Long sectionId);

    void deleteBySectionId(Long sectionId);

    @org.springframework.data.jpa.repository.Query("SELECT kp FROM KnowledgePoint kp WHERE kp.sectionId IN :sectionIds ORDER BY kp.sortOrder")
    List<KnowledgePoint> findBySectionIdIn(@org.springframework.data.repository.query.Param("sectionIds") List<Long> sectionIds);
}
