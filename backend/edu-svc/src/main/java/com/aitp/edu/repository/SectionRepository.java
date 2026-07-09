package com.aitp.edu.repository;

import com.aitp.edu.entity.Section;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface SectionRepository extends JpaRepository<Section, Long> {

    List<Section> findByChapterIdOrderBySortOrderAsc(Long chapterId);

    void deleteByChapterId(Long chapterId);

    int countByChapterId(Long chapterId);

    @org.springframework.data.jpa.repository.Query("SELECT s FROM Section s WHERE s.chapterId IN :chapterIds ORDER BY s.sortOrder")
    List<Section> findByChapterIdIn(@org.springframework.data.repository.query.Param("chapterIds") List<Long> chapterIds);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("DELETE FROM Section s WHERE s.chapterId = :chapterId")
    void deleteAllByChapterId(@org.springframework.data.repository.query.Param("chapterId") Long chapterId);
}
