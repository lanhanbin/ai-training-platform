package com.aitp.lab.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "datasets")
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class Dataset {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "dataset_type", nullable = false, length = 30)
    private String datasetType; // IMAGE / TEXT / TABULAR / AUDIO / VIDEO

    @Column(name = "storage_path", nullable = false, length = 500)
    private String storagePath;

    @Column(name = "file_count")
    @Builder.Default
    private Integer fileCount = 0;

    @Column(name = "total_size_mb", precision = 10, scale = 2)
    @Builder.Default
    private Double totalSizeMb = 0.0;

    @Column(name = "uploader_id")
    private Long uploaderId;

    @Column(name = "experiment_id")
    private Long experimentId;

    @Column(length = 20)
    @Builder.Default
    private String visibility = "COURSE"; // PRIVATE / COURSE / PUBLIC

    @Column(columnDefinition = "JSONB DEFAULT '[]'")
    @JdbcTypeCode(SqlTypes.JSON)
    @Builder.Default
    private List<String> tags = List.of();

    @Builder.Default
    private Short status = 1;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() { createdAt = LocalDateTime.now(); }
}
