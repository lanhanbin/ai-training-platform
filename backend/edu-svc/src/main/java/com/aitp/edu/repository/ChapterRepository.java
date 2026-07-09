package com.aitp.edu.repository;

import com.aitp.edu.entity.Chapter;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface ChapterRepository extends JpaRepository<Chapter, Long> {

    List<Chapter> findByCourseIdOrderBySortOrderAsc(Long courseId);

    void deleteByCourseId(Long courseId);

    int countByCourseId(Long courseId);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("DELETE FROM Chapter c WHERE c.courseId = :courseId")
    void deleteAllByCourseId(@org.springframework.data.repository.query.Param("courseId") Long courseId);
}
