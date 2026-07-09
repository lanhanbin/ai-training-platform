package com.aitp.admin.repository;

import com.aitp.admin.entity.SemesterArchive;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SemesterArchiveRepository extends JpaRepository<SemesterArchive, Long> {

    List<SemesterArchive> findBySemesterIdOrderByCreatedAtDesc(Long semesterId);

    Page<SemesterArchive> findBySemesterId(Long semesterId, Pageable pageable);

    List<SemesterArchive> findByCourseIdOrderByCreatedAtDesc(Long courseId);

    Optional<SemesterArchive> findBySemesterIdAndCourseIdAndClassId(Long semesterId, Long courseId, Long classId);

    void deleteBySemesterIdAndCourseIdAndClassId(Long semesterId, Long courseId, Long classId);
}
