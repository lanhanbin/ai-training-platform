package com.aitp.admin.service;

import com.aitp.admin.entity.RefreshTokenEntity;
import com.aitp.admin.entity.User;
import com.aitp.admin.repository.PermissionRepository;
import com.aitp.admin.repository.RefreshTokenRepository;
import com.aitp.admin.repository.UserRepository;
import com.aitp.shared.constant.RoleConstant;
import com.aitp.shared.dto.*;
import com.aitp.shared.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PermissionRepository permissionRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtTokenProvider jwtTokenProvider;
    private final PasswordEncoder passwordEncoder;

    // ==================== 登录 ====================

    @Transactional
    public TokenResponse login(LoginRequest request, String ipAddress) {
        // 1. 查找用户
        User user = userRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new AuthException("用户名或密码错误"));

        // 2. 校验状态
        if (user.isDisabled()) {
            throw new AuthException("该账号已被停用，请联系管理员");
        }
        if (user.isLocked()) {
            throw new AuthException("该账号已被锁定，请稍后再试");
        }

        // 3. 校验密码
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            log.warn("登录失败: 用户 {} 密码错误", request.getUsername());
            throw new AuthException("用户名或密码错误");
        }

        // 4. 校验角色 (如果前端传了role参数)
        if (request.getRole() != null && !request.getRole().isEmpty()) {
            String backendRole = RoleConstant.toBackend(request.getRole());
            if (!user.getRole().equalsIgnoreCase(backendRole)) {
                throw new AuthException("该账号不具备 " + request.getRole() + " 角色");
            }
        }

        // 5. 生成令牌
        Set<String> permissions = permissionRepository.findCodesByRoleCode(user.getRole());
        String accessToken = jwtTokenProvider.generateAccessToken(
                user.getId(), user.getUsername(), user.getRole(), permissions);
        String refreshToken = jwtTokenProvider.generateRefreshToken(user.getId());

        // 6. 保存 RefreshToken
        RefreshTokenEntity tokenEntity = RefreshTokenEntity.builder()
                .id(UUID.randomUUID().toString())
                .userId(user.getId())
                .token(refreshToken)
                .expiresAt(LocalDateTime.now().plusSeconds(
                        jwtTokenProvider.getRefreshExpirationMs() / 1000))
                .ipAddress(ipAddress)
                .build();
        refreshTokenRepository.save(tokenEntity);

        // 7. 更新最后登录时间
        user.setLastLoginAt(LocalDateTime.now());
        user.setLastLoginIp(ipAddress);
        userRepository.save(user);

        // 8. 构建返回
        UserInfo userInfo = buildUserInfo(user, permissions);
        log.info("用户 {} ({}) 登录成功", user.getUsername(), user.getRole());

        return TokenResponse.of(
                accessToken, refreshToken,
                jwtTokenProvider.getAccessExpirationMs(),
                jwtTokenProvider.getRefreshExpirationMs(),
                userInfo);
    }

    // ==================== 刷新令牌 ====================

    @Transactional
    public TokenResponse refresh(RefreshTokenRequest request, String ipAddress) {
        // 1. 校验 refreshToken 结构
        if (!jwtTokenProvider.validateToken(request.getRefreshToken())) {
            throw new AuthException("refreshToken 无效或已过期");
        }
        if (!jwtTokenProvider.isRefreshToken(request.getRefreshToken())) {
            throw new AuthException("令牌类型错误，请使用 refreshToken");
        }

        String userId = jwtTokenProvider.getUserId(request.getRefreshToken());

        // 2. 校验 refreshToken 在数据库中是否存在且未撤销
        RefreshTokenEntity tokenEntity = refreshTokenRepository
                .findByTokenAndRevokedFalse(request.getRefreshToken())
                .orElseThrow(() -> new AuthException("refreshToken 已失效"));
        if (!tokenEntity.isValid()) {
            throw new AuthException("refreshToken 已过期");
        }

        // 3. 查找用户
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AuthException("用户不存在"));
        if (!user.isActive()) {
            throw new AuthException("账号状态异常");
        }

        // 4. 撤销旧 refreshToken
        tokenEntity.setRevoked(true);
        refreshTokenRepository.save(tokenEntity);

        // 5. 生成新令牌
        Set<String> permissions = permissionRepository.findCodesByRoleCode(user.getRole());
        String newAccessToken = jwtTokenProvider.generateAccessToken(
                user.getId(), user.getUsername(), user.getRole(), permissions);
        String newRefreshToken = jwtTokenProvider.generateRefreshToken(user.getId());

        // 6. 保存新 RefreshToken
        RefreshTokenEntity newEntity = RefreshTokenEntity.builder()
                .id(UUID.randomUUID().toString())
                .userId(user.getId())
                .token(newRefreshToken)
                .expiresAt(LocalDateTime.now().plusSeconds(
                        jwtTokenProvider.getRefreshExpirationMs() / 1000))
                .ipAddress(ipAddress)
                .build();
        refreshTokenRepository.save(newEntity);

        UserInfo userInfo = buildUserInfo(user, permissions);
        log.info("用户 {} 刷新令牌成功", user.getUsername());

        return TokenResponse.of(
                newAccessToken, newRefreshToken,
                jwtTokenProvider.getAccessExpirationMs(),
                jwtTokenProvider.getRefreshExpirationMs(),
                userInfo);
    }

    // ==================== 登出 ====================

    @Transactional
    public void logout(String userId) {
        int revoked = refreshTokenRepository.revokeAllByUserId(userId);
        log.info("用户 {} 登出，撤销 {} 个 refreshToken", userId, revoked);
    }

    // ==================== 注册 ====================

    @Transactional
    public UserInfo register(RegisterRequest request) {
        // 1. 校验用户名唯一
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new AuthException("用户名已存在");
        }

        // 2. 校验邮箱唯一
        if (request.getEmail() != null && userRepository.existsByEmail(request.getEmail())) {
            throw new AuthException("邮箱已被注册");
        }

        // 3. 创建用户
        User user = User.builder()
                .id(UUID.randomUUID().toString())
                .username(request.getUsername())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .realName(request.getRealName())
                .role(request.getRole() != null ? request.getRole().toUpperCase() : "STUDENT")
                .email(request.getEmail())
                .phone(request.getPhone())
                .status((short) 1)
                .source("LOCAL")
                .build();
        user = userRepository.save(user);

        log.info("新用户注册: {} ({})", user.getUsername(), user.getRole());
        return buildUserInfo(user, Set.of());
    }

    // ==================== 获取当前用户 ====================

    public UserInfo getCurrentUser(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AuthException("用户不存在"));
        Set<String> permissions = permissionRepository.findCodesByRoleCode(user.getRole());
        return buildUserInfo(user, permissions);
    }

    // ==================== 辅助方法 ====================

    private UserInfo buildUserInfo(User user, Set<String> permissions) {
        return UserInfo.builder()
                .id(user.getId())
                .username(user.getUsername())
                .realName(user.getRealName())
                .role(user.getRole())
                .email(user.getEmail())
                .phone(user.getPhone())
                .avatarUrl(user.getAvatarUrl())
                .institutionId(user.getInstitutionId())
                .studentNo(user.getStudentNo())
                .teacherNo(user.getTeacherNo())
                .className(user.getClassName())
                .permissions(permissions.stream().sorted().toList())
                .build();
    }

    // ==================== 异常类 ====================

    public static class AuthException extends RuntimeException {
        public AuthException(String message) {
            super(message);
        }
    }
}
