package com.aitp.lab.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "experiment_params")
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class ExperimentParam {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "experiment_id", nullable = false)
    private Long experimentId;

    @Column(name = "param_key", nullable = false, length = 50)
    private String paramKey;

    @Column(name = "param_label", nullable = false, length = 100)
    private String paramLabel;

    @Column(name = "param_type", nullable = false, length = 20)
    private String paramType; // SLIDER / DROPDOWN / TOGGLE / INPUT / UPLOAD

    @Column(name = "default_value", length = 200)
    private String defaultValue;

    @Column(name = "min_value", length = 50)
    private String minValue;

    @Column(name = "max_value", length = 50)
    private String maxValue;

    @Column(length = 50)
    private String step;

    @Column(columnDefinition = "JSONB")
    private String options;

    @Column(length = 20)
    private String unit;

    @Column(length = 300)
    private String description;

    @Column(name = "sort_order")
    @Builder.Default
    private Integer sortOrder = 0;
}
