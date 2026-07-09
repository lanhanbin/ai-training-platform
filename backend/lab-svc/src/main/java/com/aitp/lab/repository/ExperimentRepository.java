package com.aitp.lab.repository;

import com.aitp.lab.entity.Experiment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface ExperimentRepository extends JpaRepository<Experiment, Long> {

    Page<Experiment> findByStatus(Short status, Pageable pageable);

    List<Experiment> findByModuleAndStatus(String module, Short status);

    List<Experiment> findByLabTypeAndStatus(String labType, Short status);

    @Query("SELECT e FROM Experiment e WHERE " +
           "(:keyword IS NULL OR e.title ILIKE %:keyword% OR e.description ILIKE %:keyword%) AND " +
           "(:module IS NULL OR e.module = :module) AND " +
           "(:labType IS NULL OR e.labType = :labType) AND " +
           "(:difficulty IS NULL OR e.difficulty = :difficulty) AND " +
           "e.status = 1")
    Page<Experiment> search(@Param("keyword") String keyword,
                            @Param("module") String module,
                            @Param("labType") String labType,
                            @Param("difficulty") String difficulty,
                            Pageable pageable);

    @Query("SELECT e FROM Experiment e JOIN SectionExperiment se ON e.id = se.experimentId " +
           "WHERE se.sectionId = :sectionId AND e.status = 1")
    List<Experiment> findBySectionId(@Param("sectionId") Long sectionId);

    @Query("SELECT e FROM Experiment e JOIN SectionExperiment se ON e.id = se.experimentId " +
           "WHERE se.sectionId IN :sectionIds AND e.status = 1")
    List<Experiment> findBySectionIds(@Param("sectionIds") List<Long> sectionIds);
}
