package com.aitp.edu.service;

import com.aitp.edu.entity.Course;
import com.aitp.edu.entity.LearningProgress;
import com.aitp.edu.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class LearningProgressService {

    private final LearningProgressRepository progressRepo;
    private final CourseRepository courseRepo;
    private final ChapterRepository chapterRepo;
    private final SectionRepository sectionRepo;
    private final KnowledgePointRepository kpRepo;

    /**
     * 选课：创建学习进度记录
     */
    @Transactional
    public LearningProgress enrollCourse(String userId, Long courseId) {
        Optional<LearningProgress> existing = progressRepo.findByUserIdAndCourseId(userId, courseId);
        if (existing.isPresent()) {
            throw new IllegalStateException("已选此课程，无需重复选课");
        }

        Course course = courseRepo.findById(courseId)
            .orElseThrow(() -> new NoSuchElementException("课程不存在"));

        if (!"PUBLISHED".equals(course.getStatus())) {
            throw new IllegalStateException("课程尚未发布，无法选课");
        }

        // 计算总节数和实验数
        int totalSections = countSectionsForCourse(courseId);
        int totalLabs = countLabsForCourse(courseId);

        LearningProgress lp = LearningProgress.builder()
            .userId(userId)
            .courseId(courseId)
            .totalSections(totalSections)
            .totalLabs(totalLabs)
            .completedSections(0)
            .completedLabs(0)
            .progressPct(0.0)
            .startedAt(LocalDateTime.now())
            .lastAccessAt(LocalDateTime.now())
            .build();
        lp = progressRepo.save(lp);
        log.info("选课成功: userId={}, courseId={}", userId, courseId);
        return lp;
    }

    /**
     * 退课
     */
    @Transactional
    public void unenrollCourse(String userId, Long courseId) {
        LearningProgress lp = progressRepo.findByUserIdAndCourseId(userId, courseId)
            .orElseThrow(() -> new NoSuchElementException("未选修该课程"));
        progressRepo.delete(lp);
        log.info("退课成功: userId={}, courseId={}", userId, courseId);
    }

    /**
     * 获取用户所有课程进度
     */
    public List<Map<String, Object>> getUserProgress(String userId) {
        List<LearningProgress> progressList = progressRepo.findByUserIdOrderByLastAccessAtDesc(userId);
        return progressList.stream().map(lp -> {
            Course course = courseRepo.findById(lp.getCourseId()).orElse(null);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("progressId", lp.getId());
            result.put("courseId", lp.getCourseId());
            result.put("courseTitle", course != null ? course.getTitle() : "(已删除)");
            result.put("coverUrl", course != null ? course.getCoverUrl() : null);
            result.put("totalSections", lp.getTotalSections());
            result.put("completedSections", lp.getCompletedSections());
            result.put("totalLabs", lp.getTotalLabs());
            result.put("completedLabs", lp.getCompletedLabs());
            result.put("progressPct", lp.getProgressPct());
            result.put("totalScore", lp.getTotalScore());
            result.put("startedAt", lp.getStartedAt());
            result.put("lastAccessAt", lp.getLastAccessAt());
            result.put("completedAt", lp.getCompletedAt());
            return result;
        }).collect(Collectors.toList());
    }

    /**
     * 获取单门课程进度
     */
    public Map<String, Object> getCourseProgress(String userId, Long courseId) {
        LearningProgress lp = progressRepo.findByUserIdAndCourseId(userId, courseId)
            .orElse(null);
        Course course = courseRepo.findById(courseId)
            .orElseThrow(() -> new NoSuchElementException("课程不存在"));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("courseId", courseId);
        result.put("courseTitle", course.getTitle());
        result.put("enrolled", lp != null);
        if (lp != null) {
            result.put("progressId", lp.getId());
            result.put("totalSections", lp.getTotalSections());
            result.put("completedSections", lp.getCompletedSections());
            result.put("totalLabs", lp.getTotalLabs());
            result.put("completedLabs", lp.getCompletedLabs());
            result.put("progressPct", lp.getProgressPct());
            result.put("totalScore", lp.getTotalScore());
            result.put("startedAt", lp.getStartedAt());
            result.put("lastAccessAt", lp.getLastAccessAt());
            result.put("completedAt", lp.getCompletedAt());
        }
        return result;
    }

    /**
     * 更新最近访问时间
     */
    @Transactional
    public void touchProgress(String userId, Long courseId) {
        progressRepo.findByUserIdAndCourseId(userId, courseId).ifPresent(lp -> {
            lp.setLastAccessAt(LocalDateTime.now());
            progressRepo.save(lp);
        });
    }

    /**
     * 标记节为完成，重新计算进度百分比
     */
    @Transactional
    public void completeSection(String userId, Long courseId) {
        LearningProgress lp = progressRepo.findByUserIdAndCourseId(userId, courseId)
            .orElseThrow(() -> new NoSuchElementException("未选修该课程"));

        int completed = lp.getCompletedSections() + 1;
        lp.setCompletedSections(completed);
        if (lp.getTotalSections() > 0) {
            lp.setProgressPct(Math.min(100.0, (double) completed / lp.getTotalSections() * 100));
        }
        if (completed >= lp.getTotalSections() && lp.getCompletedAt() == null) {
            lp.setCompletedAt(LocalDateTime.now());
        }
        lp.setLastAccessAt(LocalDateTime.now());
        progressRepo.save(lp);
    }

    public List<Map<String, Object>> getCourseStudents(Long courseId) {
        return progressRepo.findByCourseId(courseId).stream()
            .map(lp -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("userId", lp.getUserId());
                m.put("courseId", lp.getCourseId());
                m.put("progressPct", lp.getProgressPct());
                m.put("completedSections", lp.getCompletedSections());
                m.put("totalSections", lp.getTotalSections());
                m.put("lastAccessAt", lp.getLastAccessAt());
                return m;
            }).collect(Collectors.toList());
    }

    private int countSectionsForCourse(Long courseId) {
        return chapterRepo.findByCourseIdOrderBySortOrderAsc(courseId).stream()
            .mapToInt(ch -> sectionRepo.countByChapterId(ch.getId()))
            .sum();
    }

    private int countLabsForCourse(Long courseId) {
        return chapterRepo.findByCourseIdOrderBySortOrderAsc(courseId).stream()
            .flatMap(ch -> sectionRepo.findByChapterIdOrderBySortOrderAsc(ch.getId()).stream())
            .filter(s -> "LAB".equals(s.getSectionType()))
            .mapToInt(s -> 1)
            .sum();
    }
}
