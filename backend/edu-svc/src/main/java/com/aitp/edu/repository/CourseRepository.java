package com.aitp.edu.repository;

import com.aitp.edu.entity.Course;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface CourseRepository extends JpaRepository<Course, Long> {

    Page<Course> findByStatus(String status, Pageable pageable);

    Page<Course> findByCreatorId(String creatorId, Pageable pageable);

    @Query("SELECT c FROM Course c WHERE " +
           "(:keyword IS NULL OR c.title ILIKE %:keyword% OR c.description ILIKE %:keyword%) AND " +
           "(:direction IS NULL OR c.aiXDirection = :direction) AND " +
           "(:difficulty IS NULL OR c.difficulty = :difficulty) AND " +
           "(:status IS NULL OR c.status = :status) AND " +
           "(:type IS NULL OR c.courseType = :type)")
    Page<Course> searchCourses(
        @Param("keyword") String keyword,
        @Param("direction") String direction,
        @Param("difficulty") String difficulty,
        @Param("status") String status,
        @Param("type") String type,
        Pageable pageable
    );

    @Query("SELECT c FROM Course c WHERE c.status = 'PUBLISHED' ORDER BY c.createdAt DESC")
    List<Course> findPublishedRecent(Pageable pageable);

    long countByStatus(String status);

    long countByCreatorId(String creatorId);

    @Query("SELECT c FROM Course c WHERE c.status = 'PUBLISHED' AND " +
           "(:keyword IS NULL OR c.title ILIKE %:keyword%) AND " +
           "(:direction IS NULL OR c.aiXDirection = :direction)")
    Page<Course> findPublishedForStudent(
        @Param("keyword") String keyword,
        @Param("direction") String direction,
        Pageable pageable
    );
}
