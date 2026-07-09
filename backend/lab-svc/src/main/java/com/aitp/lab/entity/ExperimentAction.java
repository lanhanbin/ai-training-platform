package com.aitp.lab.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "experiment_actions")
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class ExperimentAction {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "instance_id", nullable = false)
    private Long instanceId;

    @Column(name = "action_type", nullable = false, length = 30)
    private String actionType;

    @Column(name = "action_data", columnDefinition = "JSONB")
    private String actionData;

    @Column(name = "timestamp")
    private LocalDateTime timestamp;

    @PrePersist
    protected void onCreate() { timestamp = LocalDateTime.now(); }
}
