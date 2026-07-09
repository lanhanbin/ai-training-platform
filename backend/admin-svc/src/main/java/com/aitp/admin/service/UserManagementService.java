package com.aitp.admin.service;

import com.aitp.admin.entity.User;
import com.aitp.admin.repository.UserRepository;
import com.aitp.shared.dto.UserInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserManagementService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    // ==================== 用户列表与搜索 ====================

    public Page<User> listUsers(Pageable pageable) {
        return userRepository.findAll(pageable);
    }

    public Optional<User> getUserById(String id) {
        return userRepository.findById(id);
    }

    public Optional<User> getUserByUsername(String username) {
        return userRepository.findByUsername(username);
    }

    @Transactional
    public User createUser(User user) {
        if (userRepository.existsByUsername(user.getUsername())) {
            throw new IllegalArgumentException("用户名已存在: " + user.getUsername());
        }
        if (user.getEmail() != null && userRepository.existsByEmail(user.getEmail())) {
            throw new IllegalArgumentException("邮箱已被注册: " + user.getEmail());
        }

        user.setId(UUID.randomUUID().toString());
        user.setPasswordHash(passwordEncoder.encode(user.getPasswordHash()));
        if (user.getStatus() == null) user.setStatus((short) 1);
        if (user.getSource() == null) user.setSource("LOCAL");
        if (user.getRole() == null) user.setRole("STUDENT");

        log.info("管理员创建用户: {} (角色: {})", user.getUsername(), user.getRole());
        return userRepository.save(user);
    }

    @Transactional
    public User updateUser(String id, Map<String, Object> updates) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("用户不存在: " + id));

        if (updates.containsKey("realName")) user.setRealName((String) updates.get("realName"));
        if (updates.containsKey("email")) user.setEmail((String) updates.get("email"));
        if (updates.containsKey("phone")) user.setPhone((String) updates.get("phone"));
        if (updates.containsKey("className")) user.setClassName((String) updates.get("className"));
        if (updates.containsKey("grade")) user.setGrade((String) updates.get("grade"));
        if (updates.containsKey("studentNo")) user.setStudentNo((String) updates.get("studentNo"));
        if (updates.containsKey("teacherNo")) user.setTeacherNo((String) updates.get("teacherNo"));
        if (updates.containsKey("departmentId")) user.setDepartmentId((String) updates.get("departmentId"));
        if (updates.containsKey("majorId")) user.setMajorId((String) updates.get("majorId"));

        log.info("更新用户信息: {}", user.getUsername());
        return userRepository.save(user);
    }

    @Transactional
    public User updateUserRole(String id, String newRole) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("用户不存在: " + id));

        Set<String> validRoles = Set.of("STUDENT", "TEACHER", "ADMIN", "ACADEMIC_AFFAIRS", "SUPER_ADMIN");
        if (!validRoles.contains(newRole)) {
            throw new IllegalArgumentException("无效的角色: " + newRole);
        }

        log.info("修改用户角色: {} -> {} (操作者)", user.getUsername(), newRole);
        user.setRole(newRole);
        return userRepository.save(user);
    }

    @Transactional
    public User updateUserStatus(String id, Short newStatus) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("用户不存在: " + id));

        if (newStatus != 1 && newStatus != 0 && newStatus != -1) {
            throw new IllegalArgumentException("无效的状态: " + newStatus + " (支持: 1=正常, 0=停用, -1=锁定)");
        }

        log.info("修改用户状态: {} -> {} (操作者)", user.getUsername(), newStatus);
        user.setStatus(newStatus);
        return userRepository.save(user);
    }

    @Transactional
    public void resetPassword(String id, String newPassword) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("用户不存在: " + id));

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        log.info("管理员重置用户密码: {}", user.getUsername());
    }

    @Transactional
    public void deleteUser(String id) {
        if (!userRepository.existsById(id)) {
            throw new NoSuchElementException("用户不存在: " + id);
        }
        userRepository.deleteById(id);
        log.info("管理员删除用户: {}", id);
    }

    // ==================== 统计 ====================

    public Map<String, Object> getUserStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalUsers", userRepository.count());
        stats.put("activeUsers", userRepository.count());
        return stats;
    }

    public UserInfo toUserInfo(User user) {
        return UserInfo.builder()
                .id(user.getId())
                .username(user.getUsername())
                .realName(user.getRealName())
                .role(user.getRole())
                .email(user.getEmail())
                .phone(user.getPhone())
                .studentNo(user.getStudentNo())
                .teacherNo(user.getTeacherNo())
                .className(user.getClassName())
                .institutionId(user.getInstitutionId())
                .build();
    }
}
