package com.aitp.edu.repository;

import com.aitp.edu.entity.LearningProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface LearningProgressRepository extends JpaRepository<LearningProgress, Long> {

    Optional<LearningProgress> findByUserIdAndCourseId(String userId, Long courseId);

    List<LearningProgress> findByUserId(String userId);

    List<LearningProgress> findByUserIdOrderByLastAccessAtDesc(String userId);

    List<LearningProgress> findByCourseId(Long courseId);

    long countByCourseId(Long courseId);

    long countByUserIdAndCompletedSectionsGreaterThan(String userId, int threshold);
}
