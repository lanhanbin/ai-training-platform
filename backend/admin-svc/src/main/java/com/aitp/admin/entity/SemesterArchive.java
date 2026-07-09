package com.aitp.admin.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "semester_archives", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"semester_id", "course_id", "class_id"})
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SemesterArchive {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "semester_id", nullable = false)
    private Long semesterId;

    @Column(name = "course_id")
    private Long courseId;

    @Column(name = "class_id")
    private Long classId;

    @Column(name = "archive_data", nullable = false, columnDefinition = "jsonb")
    private String archiveData; // 完整归档数据（课程/成绩/实验/报告）

    @Column(name = "data_size_mb", precision = 8, scale = 2)
    private BigDecimal dataSizeMb;

    @Column(name = "storage_path", length = 500)
    private String storagePath;

    @Column(name = "archived_by")
    private Long archivedBy;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
