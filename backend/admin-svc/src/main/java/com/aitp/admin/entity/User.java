package com.aitp.admin.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "real_name", nullable = false, length = 50)
    private String realName;

    /** STUDENT / TEACHER / ADMIN / ACADEMIC_AFFAIRS / SUPER_ADMIN */
    @Column(nullable = false, length = 20)
    private String role;

    @Column(length = 100)
    private String email;

    @Column(length = 20)
    private String phone;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @Column(name = "institution_id", length = 36)
    private String institutionId;

    @Column(name = "department_id", length = 36)
    private String departmentId;

    @Column(name = "major_id", length = 36)
    private String majorId;

    @Column(name = "student_no", length = 50)
    private String studentNo;

    @Column(name = "teacher_no", length = 50)
    private String teacherNo;

    @Column(name = "class_name", length = 100)
    private String className;

    @Column(length = 20)
    private String grade;

    /** 1=正常 0=停用 -1=锁定 */
    @Column(nullable = false)
    @Builder.Default
    private Short status = 1;

    /** LOCAL / LDAP / CAS */
    @Column(nullable = false, length = 10)
    @Builder.Default
    private String source = "LOCAL";

    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;

    @Column(name = "last_login_ip", length = 50)
    private String lastLoginIp;

    @Column(name = "password_updated_at")
    private LocalDateTime passwordUpdatedAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // ==================== 便捷方法 ====================

    public boolean isActive() {
        return status != null && status == 1;
    }

    public boolean isLocked() {
        return status != null && status == -1;
    }

    public boolean isDisabled() {
        return status != null && status == 0;
    }
}
