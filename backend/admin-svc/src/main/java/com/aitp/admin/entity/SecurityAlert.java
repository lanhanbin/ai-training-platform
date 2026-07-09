package com.aitp.admin.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "security_alerts")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SecurityAlert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "alert_type", nullable = false, length = 50)
    private String alertType; // UNUSUAL_LOGIN / IP_CHANGE / BRUTE_FORCE / PERMISSION_ESCALATION

    @Column(name = "user_id")
    private Long userId;

    @Column(length = 10)
    @Builder.Default
    private String severity = "MEDIUM"; // LOW / MEDIUM / HIGH / CRITICAL

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(columnDefinition = "jsonb")
    private String detail;

    @Column(name = "is_handled")
    @Builder.Default
    private Boolean isHandled = false;

    @Column(name = "handled_by")
    private Long handledBy;

    @Column(name = "handled_at")
    private LocalDateTime handledAt;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
