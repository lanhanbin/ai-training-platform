package com.aitp.edu.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.List;

// ======== 请求 DTO ========

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CourseCreateRequest {
    @NotBlank @Size(max = 200)
    private String title;
    private String description;
    private String coverUrl;
    private String courseType = "PUBLIC";
    private String aiXDirection;
    private String difficulty = "BEGINNER";
    private Integer totalHours = 0;
    private Integer theoryHours = 0;
    private Integer labHours = 0;
    private List<String> tags;
}

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CourseUpdateRequest {
    private String title;
    private String description;
    private String coverUrl;
    private String courseType;
    private String aiXDirection;
    private String difficulty;
    private Integer totalHours;
    private Integer theoryHours;
    private Integer labHours;
    private List<String> tags;
}

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChapterCreateRequest {
    @NotBlank @Size(max = 200)
    private String title;
    private String description;
    private Integer sortOrder = 0;
    private Integer theoryHours = 0;
    private Integer labHours = 0;
    private List<SectionCreateRequest> sections;
}

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SectionCreateRequest {
    @NotBlank @Size(max = 200)
    private String title;
    private String description;
    @NotBlank
    private String sectionType;
    private Integer sortOrder = 0;
    private Integer estimatedMinutes = 45;
    private List<KnowledgePointCreateRequest> knowledgePoints;
}

@Data
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgePointCreateRequest {
    @NotBlank @Size(max = 200)
    private String title;
    @NotBlank
    private String contentType;
    private String contentUrl;
    private String contentText;
    private Integer durationSeconds;
    private Integer sortOrder = 0;
    private Boolean required = true;
}

// ======== 响应 DTO ========

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CourseResponse {
    private Long id;
    private String title;
    private String description;
    private String coverUrl;
    private String creatorId;
    private String creatorName;
    private String courseType;
    private String aiXDirection;
    private String difficulty;
    private Integer totalHours;
    private Integer theoryHours;
    private Integer labHours;
    private String status;
    private Integer version;
    private Long copyFromId;
    private List<String> tags;
    private Integer chapterCount;
    private Integer studentCount;
    private String createdAt;
    private String updatedAt;
}

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChapterResponse {
    private Long id;
    private Long courseId;
    private String title;
    private String description;
    private Integer sortOrder;
    private Integer theoryHours;
    private Integer labHours;
    private Integer sectionCount;
    private List<SectionResponse> sections;
    private String createdAt;
}

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SectionResponse {
    private Long id;
    private Long chapterId;
    private String title;
    private String description;
    private String sectionType;
    private Integer sortOrder;
    private Integer estimatedMinutes;
    private List<KnowledgePointResponse> knowledgePoints;
    private String createdAt;
}

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgePointResponse {
    private Long id;
    private Long sectionId;
    private String title;
    private String contentType;
    private String contentUrl;
    private String contentText;
    private Integer durationSeconds;
    private Integer sortOrder;
    private Boolean required;
}

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CourseListItem {
    private Long id;
    private String title;
    private String description;
    private String coverUrl;
    private String creatorName;
    private String aiXDirection;
    private String difficulty;
    private Integer totalHours;
    private String status;
    private List<String> tags;
    private Integer chapterCount;
    private Integer studentCount;
    private String createdAt;
}

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PageResult<T> {
    private List<T> items;
    private long total;
    private int page;
    private int size;
    private int totalPages;
}
