package com.aitp.lab.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "section_experiments")
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class SectionExperiment {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "section_id", nullable = false)
    private Long sectionId;

    @Column(name = "experiment_id", nullable = false)
    private Long experimentId;
}
