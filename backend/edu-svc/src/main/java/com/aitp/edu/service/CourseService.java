package com.aitp.edu.service;

import com.aitp.edu.dto.*;
import com.aitp.edu.entity.*;
import com.aitp.edu.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CourseService {

    private final CourseRepository courseRepository;
    private final ChapterRepository chapterRepository;
    private final SectionRepository sectionRepository;
    private final KnowledgePointRepository knowledgePointRepository;

    // ==================== 课程 CRUD ====================

    public PageResult<CourseListItem> searchCourses(String keyword, String direction, String difficulty,
                                                     String status, String type, int page, int size) {
        Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Course> result = courseRepository.searchCourses(
            StringUtils.hasText(keyword) ? keyword : null,
            StringUtils.hasText(direction) ? direction : null,
            StringUtils.hasText(difficulty) ? difficulty : null,
            StringUtils.hasText(status) ? status : null,
            StringUtils.hasText(type) ? type : null,
            pageable
        );

        List<CourseListItem> items = result.getContent().stream().map(c -> CourseListItem.builder()
            .id(c.getId())
            .title(c.getTitle())
            .description(c.getDescription())
            .coverUrl(c.getCoverUrl())
            .creatorName(c.getCreatorName())
            .aiXDirection(c.getAiXDirection())
            .difficulty(c.getDifficulty())
            .totalHours(c.getTotalHours())
            .status(c.getStatus())
            .tags(parseTags(c.getTags()))
            .chapterCount(c.getChapterCount())
            .studentCount(c.getStudentCount())
            .createdAt(c.getCreatedAt() != null ? c.getCreatedAt().toString() : null)
            .build()).collect(Collectors.toList());

        return PageResult.<CourseListItem>builder()
            .items(items).total(result.getTotalElements())
            .page(page).size(size).totalPages(result.getTotalPages())
            .build();
    }

    public PageResult<CourseListItem> listTeacherCourses(String creatorId, int page, int size) {
        Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "updatedAt"));
        Page<Course> result = courseRepository.findByCreatorId(creatorId, pageable);

        List<CourseListItem> items = result.getContent().stream().map(c -> {
            int chCount = chapterRepository.countByCourseId(c.getId());
            return CourseListItem.builder()
                .id(c.getId()).title(c.getTitle()).description(c.getDescription())
                .coverUrl(c.getCoverUrl()).creatorName(c.getCreatorName())
                .aiXDirection(c.getAiXDirection()).difficulty(c.getDifficulty())
                .totalHours(c.getTotalHours()).status(c.getStatus())
                .tags(parseTags(c.getTags())).chapterCount(chCount).studentCount(0)
                .createdAt(c.getCreatedAt() != null ? c.getCreatedAt().toString() : null)
                .build();
        }).collect(Collectors.toList());

        return PageResult.<CourseListItem>builder()
            .items(items).total(result.getTotalElements())
            .page(page).size(size).totalPages(result.getTotalPages())
            .build();
    }

    public PageResult<CourseListItem> listPublishedCourses(String keyword, String direction, int page, int size) {
        Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Course> result = courseRepository.findPublishedForStudent(
            StringUtils.hasText(keyword) ? keyword : null,
            StringUtils.hasText(direction) ? direction : null,
            pageable
        );

        List<CourseListItem> items = result.getContent().stream().map(c -> {
            int chCount = chapterRepository.countByCourseId(c.getId());
            return CourseListItem.builder()
                .id(c.getId()).title(c.getTitle()).description(c.getDescription())
                .coverUrl(c.getCoverUrl()).creatorName(c.getCreatorName())
                .aiXDirection(c.getAiXDirection()).difficulty(c.getDifficulty())
                .totalHours(c.getTotalHours()).status(c.getStatus())
                .tags(parseTags(c.getTags())).chapterCount(chCount).studentCount(0)
                .createdAt(c.getCreatedAt() != null ? c.getCreatedAt().toString() : null)
                .build();
        }).collect(Collectors.toList());

        return PageResult.<CourseListItem>builder()
            .items(items).total(result.getTotalElements())
            .page(page).size(size).totalPages(result.getTotalPages())
            .build();
    }

    public CourseResponse getCourseDetail(Long courseId) {
        Course course = courseRepository.findById(courseId)
            .orElseThrow(() -> new NoSuchElementException("课程不存在: " + courseId));

        List<ChapterResponse> chapters = loadChaptersWithSections(courseId);
        int kpCount = chapters.stream()
            .mapToInt(ch -> ch.getSections() != null ? ch.getSections().stream()
                .mapToInt(s -> s.getKnowledgePoints() != null ? s.getKnowledgePoints().size() : 0).sum() : 0)
            .sum();

        return CourseResponse.builder()
            .id(course.getId()).title(course.getTitle()).description(course.getDescription())
            .coverUrl(course.getCoverUrl()).creatorId(course.getCreatorId()).creatorName(course.getCreatorName())
            .courseType(course.getCourseType()).aiXDirection(course.getAiXDirection())
            .difficulty(course.getDifficulty()).totalHours(course.getTotalHours())
            .theoryHours(course.getTheoryHours()).labHours(course.getLabHours())
            .status(course.getStatus()).version(course.getVersion()).copyFromId(course.getCopyFromId())
            .tags(parseTags(course.getTags())).chapterCount(chapters.size()).studentCount(course.getStudentCount())
            .createdAt(course.getCreatedAt() != null ? course.getCreatedAt().toString() : null)
            .updatedAt(course.getUpdatedAt() != null ? course.getUpdatedAt().toString() : null)
            .build();
    }

    // ==================== 课程创建/更新/删除 ====================

    @Transactional
    public CourseResponse createCourse(CourseCreateRequest req, String creatorId) {
        Course course = Course.builder()
            .title(req.getTitle())
            .description(req.getDescription())
            .coverUrl(req.getCoverUrl())
            .creatorId(creatorId)
            .courseType(req.getCourseType() != null ? req.getCourseType() : "PUBLIC")
            .aiXDirection(req.getAiXDirection())
            .difficulty(req.getDifficulty() != null ? req.getDifficulty() : "BEGINNER")
            .totalHours(req.getTotalHours() != null ? req.getTotalHours() : 0)
            .theoryHours(req.getTheoryHours() != null ? req.getTheoryHours() : 0)
            .labHours(req.getLabHours() != null ? req.getLabHours() : 0)
            .status("DRAFT")
            .version(1)
            .tags(req.getTags() != null ? listToJson(req.getTags()) : "[]")
            .build();

        course = courseRepository.save(course);
        log.info("课程已创建: id={}, title={}, creator={}", course.getId(), course.getTitle(), creatorId);
        return toResponse(course);
    }

    @Transactional
    public CourseResponse updateCourse(Long courseId, CourseUpdateRequest req, String userId) {
        Course course = courseRepository.findById(courseId)
            .orElseThrow(() -> new NoSuchElementException("课程不存在: " + courseId));

        // 只有创建者可以编辑
        if (!course.getCreatorId().equals(userId)) {
            throw new SecurityException("无权编辑此课程");
        }

        if (StringUtils.hasText(req.getTitle())) course.setTitle(req.getTitle());
        if (req.getDescription() != null) course.setDescription(req.getDescription());
        if (req.getCoverUrl() != null) course.setCoverUrl(req.getCoverUrl());
        if (req.getCourseType() != null) course.setCourseType(req.getCourseType());
        if (req.getAiXDirection() != null) course.setAiXDirection(req.getAiXDirection());
        if (req.getDifficulty() != null) course.setDifficulty(req.getDifficulty());
        if (req.getTotalHours() != null) course.setTotalHours(req.getTotalHours());
        if (req.getTheoryHours() != null) course.setTheoryHours(req.getTheoryHours());
        if (req.getLabHours() != null) course.setLabHours(req.getLabHours());
        if (req.getTags() != null) course.setTags(listToJson(req.getTags()));

        course = courseRepository.save(course);
        log.info("课程已更新: id={}", course.getId());
        return toResponse(course);
    }

    @Transactional
    public void deleteCourse(Long courseId, String userId) {
        Course course = courseRepository.findById(courseId)
            .orElseThrow(() -> new NoSuchElementException("课程不存在: " + courseId));

        if (!course.getCreatorId().equals(userId)) {
            throw new SecurityException("无权删除此课程");
        }
        // 级联删除：章节 → 节 → 知识点
        List<Chapter> chapters = chapterRepository.findByCourseIdOrderBySortOrderAsc(courseId);
        for (Chapter ch : chapters) {
            List<Section> sections = sectionRepository.findByChapterIdOrderBySortOrderAsc(ch.getId());
            for (Section sec : sections) {
                knowledgePointRepository.deleteBySectionId(sec.getId());
            }
            sectionRepository.deleteAllByChapterId(ch.getId());
        }
        chapterRepository.deleteAllByCourseId(courseId);
        courseRepository.delete(course);
        log.info("课程已删除: id={}", courseId);
    }

    // ==================== 课程状态流转 ====================

    @Transactional
    public CourseResponse publishCourse(Long courseId, String userId) {
        Course course = courseRepository.findById(courseId)
            .orElseThrow(() -> new NoSuchElementException("课程不存在: " + courseId));

        if (!course.getCreatorId().equals(userId)) {
            throw new SecurityException("无权发布此课程");
        }
        if (!"DRAFT".equals(course.getStatus())) {
            throw new IllegalStateException("只有草稿状态的课程可以发布");
        }
        // 至少有 1 个章节才能发布
        if (chapterRepository.countByCourseId(courseId) == 0) {
            throw new IllegalStateException("课程至少需要一个章节才能发布");
        }

        course.setStatus("PUBLISHED");
        course = courseRepository.save(course);
        log.info("课程已发布: id={}", courseId);
        return toResponse(course);
    }

    @Transactional
    public CourseResponse archiveCourse(Long courseId, String userId) {
        Course course = courseRepository.findById(courseId)
            .orElseThrow(() -> new NoSuchElementException("课程不存在: " + courseId));

        if (!course.getCreatorId().equals(userId)) {
            throw new SecurityException("无权归档此课程");
        }
        course.setStatus("ARCHIVED");
        course = courseRepository.save(course);
        log.info("课程已归档: id={}", courseId);
        return toResponse(course);
    }

    @Transactional
    public CourseResponse revertToDraft(Long courseId, String userId) {
        Course course = courseRepository.findById(courseId)
            .orElseThrow(() -> new NoSuchElementException("课程不存在: " + courseId));
        if (!course.getCreatorId().equals(userId)) {
            throw new SecurityException("无权操作此课程");
        }
        course.setStatus("DRAFT");
        course = courseRepository.save(course);
        return toResponse(course);
    }

    // ==================== 章节管理 ====================

    @Transactional
    public ChapterResponse addChapter(Long courseId, ChapterCreateRequest req) {
        courseRepository.findById(courseId)
            .orElseThrow(() -> new NoSuchElementException("课程不存在: " + courseId));

        Chapter chapter = Chapter.builder()
            .courseId(courseId).title(req.getTitle()).description(req.getDescription())
            .sortOrder(req.getSortOrder() != null ? req.getSortOrder() : 0)
            .theoryHours(req.getTheoryHours() != null ? req.getTheoryHours() : 0)
            .labHours(req.getLabHours() != null ? req.getLabHours() : 0)
            .build();
        chapter = chapterRepository.save(chapter);

        // 同时创建章节下的节
        List<SectionResponse> sectionRespList = new ArrayList<>();
        if (req.getSections() != null) {
            for (SectionCreateRequest sReq : req.getSections()) {
                SectionResponse sr = addSectionInternal(chapter.getId(), sReq);
                sectionRespList.add(sr);
            }
        }

        // 更新课程总学时
        recalcCourseHours(courseId);

        return ChapterResponse.builder()
            .id(chapter.getId()).courseId(chapter.getCourseId())
            .title(chapter.getTitle()).description(chapter.getDescription())
            .sortOrder(chapter.getSortOrder()).theoryHours(chapter.getTheoryHours())
            .labHours(chapter.getLabHours()).sectionCount(sectionRespList.size())
            .sections(sectionRespList)
            .createdAt(chapter.getCreatedAt() != null ? chapter.getCreatedAt().toString() : null)
            .build();
    }

    @Transactional
    public void updateChaptersOrder(Long courseId, List<Map<String, Object>> orderedChapters) {
        // orderedChapters: [{id: 1, sortOrder: 0}, {id: 2, sortOrder: 1}, ...]
        for (Map<String, Object> item : orderedChapters) {
            Long chapterId = ((Number) item.get("id")).longValue();
            Integer sortOrder = ((Number) item.get("sortOrder")).intValue();
            Chapter ch = chapterRepository.findById(chapterId)
                .orElseThrow(() -> new NoSuchElementException("章节不存在: " + chapterId));
            if (!ch.getCourseId().equals(courseId)) {
                throw new IllegalArgumentException("章节不属于指定课程");
            }
            ch.setSortOrder(sortOrder);
            chapterRepository.save(ch);
        }
        log.info("章节排序已更新: courseId={}", courseId);
    }

    @Transactional
    public ChapterResponse updateChapter(Long chapterId, ChapterCreateRequest req) {
        Chapter ch = chapterRepository.findById(chapterId)
            .orElseThrow(() -> new NoSuchElementException("章节不存在: " + chapterId));

        if (StringUtils.hasText(req.getTitle())) ch.setTitle(req.getTitle());
        if (req.getDescription() != null) ch.setDescription(req.getDescription());
        if (req.getSortOrder() != null) ch.setSortOrder(req.getSortOrder());
        if (req.getTheoryHours() != null) ch.setTheoryHours(req.getTheoryHours());
        if (req.getLabHours() != null) ch.setLabHours(req.getLabHours());
        ch = chapterRepository.save(ch);

        // 重建章节下的节（删除旧的，创建新的）
        if (req.getSections() != null) {
            sectionRepository.deleteAllByChapterId(chapterId);
            for (SectionCreateRequest sReq : req.getSections()) {
                addSectionInternal(chapterId, sReq);
            }
        }

        recalcCourseHours(ch.getCourseId());

        List<SectionResponse> sr = loadSectionsWithKPs(chapterId);
        return ChapterResponse.builder()
            .id(ch.getId()).courseId(ch.getCourseId()).title(ch.getTitle())
            .description(ch.getDescription()).sortOrder(ch.getSortOrder())
            .theoryHours(ch.getTheoryHours()).labHours(ch.getLabHours())
            .sectionCount(sr.size()).sections(sr)
            .createdAt(ch.getCreatedAt() != null ? ch.getCreatedAt().toString() : null)
            .build();
    }

    @Transactional
    public void deleteChapter(Long chapterId) {
        Chapter ch = chapterRepository.findById(chapterId)
            .orElseThrow(() -> new NoSuchElementException("章节不存在: " + chapterId));
        Long courseId = ch.getCourseId();

        List<Section> sections = sectionRepository.findByChapterIdOrderBySortOrderAsc(chapterId);
        for (Section sec : sections) {
            knowledgePointRepository.deleteBySectionId(sec.getId());
        }
        sectionRepository.deleteAllByChapterId(chapterId);
        chapterRepository.delete(ch);

        recalcCourseHours(courseId);
        log.info("章节已删除: id={}", chapterId);
    }

    // ==================== 节管理 ====================

    @Transactional
    public SectionResponse addSection(Long chapterId, SectionCreateRequest req) {
        chapterRepository.findById(chapterId)
            .orElseThrow(() -> new NoSuchElementException("章节不存在: " + chapterId));
        return addSectionInternal(chapterId, req);
    }

    @Transactional
    public SectionResponse updateSection(Long sectionId, SectionCreateRequest req) {
        Section sec = sectionRepository.findById(sectionId)
            .orElseThrow(() -> new NoSuchElementException("节不存在: " + sectionId));

        if (StringUtils.hasText(req.getTitle())) sec.setTitle(req.getTitle());
        if (req.getDescription() != null) sec.setDescription(req.getDescription());
        if (req.getSectionType() != null) sec.setSectionType(req.getSectionType());
        if (req.getSortOrder() != null) sec.setSortOrder(req.getSortOrder());
        if (req.getEstimatedMinutes() != null) sec.setEstimatedMinutes(req.getEstimatedMinutes());
        sec = sectionRepository.save(sec);

        // 重建知识点
        if (req.getKnowledgePoints() != null) {
            knowledgePointRepository.deleteBySectionId(sectionId);
            for (KnowledgePointCreateRequest kpReq : req.getKnowledgePoints()) {
                KnowledgePoint kp = KnowledgePoint.builder()
                    .sectionId(sectionId).title(kpReq.getTitle())
                    .contentType(kpReq.getContentType()).contentUrl(kpReq.getContentUrl())
                    .contentText(kpReq.getContentText()).durationSeconds(kpReq.getDurationSeconds())
                    .sortOrder(kpReq.getSortOrder() != null ? kpReq.getSortOrder() : 0)
                    .required(kpReq.getRequired() != null ? kpReq.getRequired() : true)
                    .build();
                knowledgePointRepository.save(kp);
            }
        }

        List<KnowledgePointResponse> kps = loadKnowledgePoints(sectionId);
        return SectionResponse.builder()
            .id(sec.getId()).chapterId(sec.getChapterId()).title(sec.getTitle())
            .description(sec.getDescription()).sectionType(sec.getSectionType())
            .sortOrder(sec.getSortOrder()).estimatedMinutes(sec.getEstimatedMinutes())
            .knowledgePoints(kps)
            .createdAt(sec.getCreatedAt() != null ? sec.getCreatedAt().toString() : null)
            .build();
    }

    @Transactional
    public void deleteSection(Long sectionId) {
        Section sec = sectionRepository.findById(sectionId)
            .orElseThrow(() -> new NoSuchElementException("节不存在: " + sectionId));
        knowledgePointRepository.deleteBySectionId(sectionId);
        sectionRepository.delete(sec);
    }

    // ==================== 辅助方法 ====================

    private List<ChapterResponse> loadChaptersWithSections(Long courseId) {
        List<Chapter> chapters = chapterRepository.findByCourseIdOrderBySortOrderAsc(courseId);
        return chapters.stream().map(ch -> {
            List<SectionResponse> sections = loadSectionsWithKPs(ch.getId());
            return ChapterResponse.builder()
                .id(ch.getId()).courseId(ch.getCourseId()).title(ch.getTitle())
                .description(ch.getDescription()).sortOrder(ch.getSortOrder())
                .theoryHours(ch.getTheoryHours()).labHours(ch.getLabHours())
                .sectionCount(sections.size()).sections(sections)
                .createdAt(ch.getCreatedAt() != null ? ch.getCreatedAt().toString() : null)
                .build();
        }).collect(Collectors.toList());
    }

    private List<SectionResponse> loadSectionsWithKPs(Long chapterId) {
        List<Section> sections = sectionRepository.findByChapterIdOrderBySortOrderAsc(chapterId);
        return sections.stream().map(sec -> SectionResponse.builder()
            .id(sec.getId()).chapterId(sec.getChapterId()).title(sec.getTitle())
            .description(sec.getDescription()).sectionType(sec.getSectionType())
            .sortOrder(sec.getSortOrder()).estimatedMinutes(sec.getEstimatedMinutes())
            .knowledgePoints(loadKnowledgePoints(sec.getId()))
            .createdAt(sec.getCreatedAt() != null ? sec.getCreatedAt().toString() : null)
            .build()).collect(Collectors.toList());
    }

    private List<KnowledgePointResponse> loadKnowledgePoints(Long sectionId) {
        return knowledgePointRepository.findBySectionIdOrderBySortOrderAsc(sectionId).stream()
            .map(kp -> KnowledgePointResponse.builder()
                .id(kp.getId()).sectionId(kp.getSectionId()).title(kp.getTitle())
                .contentType(kp.getContentType()).contentUrl(kp.getContentUrl())
                .contentText(kp.getContentText()).durationSeconds(kp.getDurationSeconds())
                .sortOrder(kp.getSortOrder()).required(kp.getRequired())
                .build())
            .collect(Collectors.toList());
    }

    private SectionResponse addSectionInternal(Long chapterId, SectionCreateRequest req) {
        Section sec = Section.builder()
            .chapterId(chapterId).title(req.getTitle()).description(req.getDescription())
            .sectionType(req.getSectionType())
            .sortOrder(req.getSortOrder() != null ? req.getSortOrder() : 0)
            .estimatedMinutes(req.getEstimatedMinutes() != null ? req.getEstimatedMinutes() : 45)
            .build();
        sec = sectionRepository.save(sec);

        List<KnowledgePointResponse> kpResponses = new ArrayList<>();
        if (req.getKnowledgePoints() != null) {
            for (KnowledgePointCreateRequest kpReq : req.getKnowledgePoints()) {
                KnowledgePoint kp = KnowledgePoint.builder()
                    .sectionId(sec.getId()).title(kpReq.getTitle())
                    .contentType(kpReq.getContentType()).contentUrl(kpReq.getContentUrl())
                    .contentText(kpReq.getContentText()).durationSeconds(kpReq.getDurationSeconds())
                    .sortOrder(kpReq.getSortOrder() != null ? kpReq.getSortOrder() : 0)
                    .required(kpReq.getRequired() != null ? kpReq.getRequired() : true)
                    .build();
                kp = knowledgePointRepository.save(kp);
                kpResponses.add(KnowledgePointResponse.builder()
                    .id(kp.getId()).sectionId(kp.getSectionId()).title(kp.getTitle())
                    .contentType(kp.getContentType()).contentUrl(kp.getContentUrl())
                    .contentText(kp.getContentText()).durationSeconds(kp.getDurationSeconds())
                    .sortOrder(kp.getSortOrder()).required(kp.getRequired()).build());
            }
        }

        return SectionResponse.builder()
            .id(sec.getId()).chapterId(sec.getChapterId()).title(sec.getTitle())
            .description(sec.getDescription()).sectionType(sec.getSectionType())
            .sortOrder(sec.getSortOrder()).estimatedMinutes(sec.getEstimatedMinutes())
            .knowledgePoints(kpResponses)
            .createdAt(sec.getCreatedAt() != null ? sec.getCreatedAt().toString() : null)
            .build();
    }

    private void recalcCourseHours(Long courseId) {
        List<Chapter> chapters = chapterRepository.findByCourseIdOrderBySortOrderAsc(courseId);
        int theory = chapters.stream().mapToInt(ch -> ch.getTheoryHours() != null ? ch.getTheoryHours() : 0).sum();
        int lab = chapters.stream().mapToInt(ch -> ch.getLabHours() != null ? ch.getLabHours() : 0).sum();
        Course course = courseRepository.findById(courseId).orElse(null);
        if (course != null) {
            course.setTheoryHours(theory);
            course.setLabHours(lab);
            course.setTotalHours(theory + lab);
            courseRepository.save(course);
        }
    }

    private CourseResponse toResponse(Course c) {
        int chCount = chapterRepository.countByCourseId(c.getId());
        return CourseResponse.builder()
            .id(c.getId()).title(c.getTitle()).description(c.getDescription())
            .coverUrl(c.getCoverUrl()).creatorId(c.getCreatorId()).creatorName(c.getCreatorName())
            .courseType(c.getCourseType()).aiXDirection(c.getAiXDirection())
            .difficulty(c.getDifficulty()).totalHours(c.getTotalHours())
            .theoryHours(c.getTheoryHours()).labHours(c.getLabHours())
            .status(c.getStatus()).version(c.getVersion()).copyFromId(c.getCopyFromId())
            .tags(parseTags(c.getTags())).chapterCount(chCount).studentCount(c.getStudentCount())
            .createdAt(c.getCreatedAt() != null ? c.getCreatedAt().toString() : null)
            .updatedAt(c.getUpdatedAt() != null ? c.getUpdatedAt().toString() : null)
            .build();
    }

    @SuppressWarnings("unchecked")
    private List<String> parseTags(String tagsJson) {
        if (tagsJson == null || tagsJson.isBlank() || "[]".equals(tagsJson)) return List.of();
        try {
            // 简单 JSON 数组解析：["a","b"] → [a, b]
            String inner = tagsJson.trim();
            if (inner.startsWith("[") && inner.endsWith("]")) {
                inner = inner.substring(1, inner.length() - 1).trim();
                if (inner.isEmpty()) return List.of();
                return Arrays.stream(inner.split(","))
                    .map(s -> s.trim().replaceAll("^\"|\"$", ""))
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.toList());
            }
        } catch (Exception ignored) {}
        return List.of();
    }

    private String listToJson(List<String> tags) {
        if (tags == null || tags.isEmpty()) return "[]";
        return "[" + tags.stream().map(t -> "\"" + t.replace("\"", "\\\"") + "\"")
            .collect(Collectors.joining(",")) + "]";
    }
}
