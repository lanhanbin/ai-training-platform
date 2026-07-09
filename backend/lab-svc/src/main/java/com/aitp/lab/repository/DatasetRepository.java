package com.aitp.lab.repository;

import com.aitp.lab.entity.Dataset;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface DatasetRepository extends JpaRepository<Dataset, Long> {

    List<Dataset> findByExperimentId(Long experimentId);

    Page<Dataset> findByStatus(Short status, Pageable pageable);

    @Query("SELECT d FROM Dataset d WHERE " +
           "(:keyword IS NULL OR d.name ILIKE %:keyword%) AND " +
           "(:datasetType IS NULL OR d.datasetType = :datasetType) AND " +
           "(:visibility = 'PUBLIC' OR d.visibility IN ('PUBLIC', 'COURSE')) AND " +
           "d.status = 1")
    Page<Dataset> searchAvailable(@Param("keyword") String keyword,
                                  @Param("datasetType") String datasetType,
                                  @Param("visibility") String visibility,
                                  Pageable pageable);
}
