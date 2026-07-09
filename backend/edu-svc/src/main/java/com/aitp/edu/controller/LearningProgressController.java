package com.aitp.edu.controller;

import com.aitp.edu.service.LearningProgressService;
import com.aitp.shared.dto.ApiResponse;
import com.aitp.shared.security.AuthContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/learning")
@RequiredArgsConstructor
public class LearningProgressController {

    private final LearningProgressService learningProgressService;

    @PostMapping("/enroll/{courseId}")
    public ApiResponse<Map<String, Object>> enrollCourse(@PathVariable Long courseId) {
        String userId = AuthContext.getUserId();
        learningProgressService.enrollCourse(userId, courseId);
        return ApiResponse.ok(learningProgressService.getCourseProgress(userId, courseId));
    }

    @DeleteMapping("/unenroll/{courseId}")
    public ApiResponse<Void> unenrollCourse(@PathVariable Long courseId) {
        learningProgressService.unenrollCourse(AuthContext.getUserId(), courseId);
        return ApiResponse.ok();
    }

    @GetMapping("/progress")
    public ApiResponse<List<Map<String, Object>>> myProgress() {
        return ApiResponse.ok(learningProgressService.getUserProgress(AuthContext.getUserId()));
    }

    @GetMapping("/progress/{courseId}")
    public ApiResponse<Map<String, Object>> courseProgress(@PathVariable Long courseId) {
        return ApiResponse.ok(learningProgressService.getCourseProgress(AuthContext.getUserId(), courseId));
    }

    @PostMapping("/touch/{courseId}")
    public ApiResponse<Void> touchProgress(@PathVariable Long courseId) {
        learningProgressService.touchProgress(AuthContext.getUserId(), courseId);
        return ApiResponse.ok();
    }

    @PostMapping("/complete-section/{courseId}")
    public ApiResponse<Void> completeSection(@PathVariable Long courseId) {
        learningProgressService.completeSection(AuthContext.getUserId(), courseId);
        return ApiResponse.ok();
    }

    @GetMapping("/course/{courseId}/students")
    @com.aitp.shared.security.annotation.RequireRole({"TEACHER", "SUPER_ADMIN", "ADMIN", "ACADEMIC_AFFAIRS"})
    public ApiResponse<List<Map<String, Object>>> courseStudents(@PathVariable Long courseId) {
        return ApiResponse.ok(learningProgressService.getCourseStudents(courseId));
    }
}
