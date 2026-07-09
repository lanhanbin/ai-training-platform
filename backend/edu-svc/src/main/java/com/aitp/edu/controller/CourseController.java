package com.aitp.edu.controller;

import com.aitp.edu.dto.*;
import com.aitp.edu.service.CourseService;
import com.aitp.shared.dto.ApiResponse;
import com.aitp.shared.security.AuthContext;
import com.aitp.shared.security.annotation.RequireRole;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/courses")
@RequiredArgsConstructor
public class CourseController {

    private final CourseService courseService;

    // ==================== 课程搜索与列表 ====================

    @GetMapping
    public ApiResponse<PageResult<CourseListItem>> searchCourses(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String direction,
            @RequestParam(required = false) String difficulty,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size) {
        return ApiResponse.ok(courseService.searchCourses(keyword, direction, difficulty, status, type, page, size));
    }

    @GetMapping("/my")
    @RequireRole({"TEACHER", "SUPER_ADMIN", "ADMIN"})
    public ApiResponse<PageResult<CourseListItem>> myCourses(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size) {
        String userId = AuthContext.getUserId();
        return ApiResponse.ok(courseService.listTeacherCourses(userId, page, size));
    }

    @GetMapping("/published")
    public ApiResponse<PageResult<CourseListItem>> publishedCourses(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String direction,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size) {
        return ApiResponse.ok(courseService.listPublishedCourses(keyword, direction, page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<CourseResponse> getCourse(@PathVariable Long id) {
        return ApiResponse.ok(courseService.getCourseDetail(id));
    }

    // ==================== 课程 CRUD ====================

    @PostMapping
    @RequireRole({"TEACHER", "SUPER_ADMIN", "ADMIN"})
    public ApiResponse<CourseResponse> createCourse(@Valid @RequestBody CourseCreateRequest req) {
        return ApiResponse.ok(courseService.createCourse(req, AuthContext.getUserId()));
    }

    @PutMapping("/{id}")
    @RequireRole({"TEACHER", "SUPER_ADMIN", "ADMIN"})
    public ApiResponse<CourseResponse> updateCourse(@PathVariable Long id,
                                                     @RequestBody CourseUpdateRequest req) {
        return ApiResponse.ok(courseService.updateCourse(id, req, AuthContext.getUserId()));
    }

    @DeleteMapping("/{id}")
    @RequireRole({"TEACHER", "SUPER_ADMIN", "ADMIN"})
    public ApiResponse<Void> deleteCourse(@PathVariable Long id) {
        courseService.deleteCourse(id, AuthContext.getUserId());
        return ApiResponse.ok();
    }

    // ==================== 课程状态 ====================

    @PostMapping("/{id}/publish")
    @RequireRole({"TEACHER", "SUPER_ADMIN", "ADMIN"})
    public ApiResponse<CourseResponse> publishCourse(@PathVariable Long id) {
        return ApiResponse.ok(courseService.publishCourse(id, AuthContext.getUserId()));
    }

    @PostMapping("/{id}/archive")
    @RequireRole({"TEACHER", "SUPER_ADMIN", "ADMIN"})
    public ApiResponse<CourseResponse> archiveCourse(@PathVariable Long id) {
        return ApiResponse.ok(courseService.archiveCourse(id, AuthContext.getUserId()));
    }

    @PostMapping("/{id}/revert-draft")
    @RequireRole({"TEACHER", "SUPER_ADMIN", "ADMIN"})
    public ApiResponse<CourseResponse> revertToDraft(@PathVariable Long id) {
        return ApiResponse.ok(courseService.revertToDraft(id, AuthContext.getUserId()));
    }

    // ==================== 章节管理 ====================

    @GetMapping("/{id}/chapters")
    public ApiResponse<List<ChapterResponse>> getChapters(@PathVariable Long id) {
        // 复用 getCourseDetail 中的章节加载
        CourseResponse course = courseService.getCourseDetail(id);
        return ApiResponse.ok(course.getChapterCount() != null ? List.of() : List.of());
    }

    @PostMapping("/{id}/chapters")
    @RequireRole({"TEACHER", "SUPER_ADMIN", "ADMIN"})
    public ApiResponse<ChapterResponse> addChapter(@PathVariable Long id,
                                                    @Valid @RequestBody ChapterCreateRequest req) {
        return ApiResponse.ok(courseService.addChapter(id, req));
    }

    @PutMapping("/{courseId}/chapters/{chapterId}")
    @RequireRole({"TEACHER", "SUPER_ADMIN", "ADMIN"})
    public ApiResponse<ChapterResponse> updateChapter(@PathVariable Long courseId,
                                                       @PathVariable Long chapterId,
                                                       @Valid @RequestBody ChapterCreateRequest req) {
        return ApiResponse.ok(courseService.updateChapter(chapterId, req));
    }

    @DeleteMapping("/{courseId}/chapters/{chapterId}")
    @RequireRole({"TEACHER", "SUPER_ADMIN", "ADMIN"})
    public ApiResponse<Void> deleteChapter(@PathVariable Long courseId,
                                            @PathVariable Long chapterId) {
        courseService.deleteChapter(chapterId);
        return ApiResponse.ok();
    }

    @PutMapping("/{id}/chapters/order")
    @RequireRole({"TEACHER", "SUPER_ADMIN", "ADMIN"})
    public ApiResponse<Void> updateChaptersOrder(@PathVariable Long id,
                                                  @RequestBody List<Map<String, Object>> orderedChapters) {
        courseService.updateChaptersOrder(id, orderedChapters);
        return ApiResponse.ok();
    }

    // ==================== 节管理 ====================

    @PostMapping("/{courseId}/chapters/{chapterId}/sections")
    @RequireRole({"TEACHER", "SUPER_ADMIN", "ADMIN"})
    public ApiResponse<SectionResponse> addSection(@PathVariable Long courseId,
                                                    @PathVariable Long chapterId,
                                                    @Valid @RequestBody SectionCreateRequest req) {
        return ApiResponse.ok(courseService.addSection(chapterId, req));
    }

    @PutMapping("/{courseId}/chapters/{chapterId}/sections/{sectionId}")
    @RequireRole({"TEACHER", "SUPER_ADMIN", "ADMIN"})
    public ApiResponse<SectionResponse> updateSection(@PathVariable Long courseId,
                                                       @PathVariable Long chapterId,
                                                       @PathVariable Long sectionId,
                                                       @Valid @RequestBody SectionCreateRequest req) {
        return ApiResponse.ok(courseService.updateSection(sectionId, req));
    }

    @DeleteMapping("/{courseId}/chapters/{chapterId}/sections/{sectionId}")
    @RequireRole({"TEACHER", "SUPER_ADMIN", "ADMIN"})
    public ApiResponse<Void> deleteSection(@PathVariable Long courseId,
                                            @PathVariable Long chapterId,
                                            @PathVariable Long sectionId) {
        courseService.deleteSection(sectionId);
        return ApiResponse.ok();
    }
}
