package com.aitp.admin.controller;

import com.aitp.admin.entity.User;
import com.aitp.admin.service.UserManagementService;
import com.aitp.shared.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class UserManagementController {

    private final UserManagementService userManagementService;

    // ==================== 列表与搜索 ====================

    @GetMapping
    public ApiResponse<Page<User>> listUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {
        Sort sort = sortDir.equalsIgnoreCase("asc")
                ? Sort.by(sortBy).ascending()
                : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(page, size, sort);
        return ApiResponse.success(userManagementService.listUsers(pageable));
    }

    @GetMapping("/{id}")
    public ApiResponse<User> getUser(@PathVariable String id) {
        return userManagementService.getUserById(id)
                .map(ApiResponse::success)
                .orElse(ApiResponse.error(404, "用户不存在"));
    }

    @GetMapping("/search")
    public ApiResponse<User> searchByUsername(@RequestParam String username) {
        return userManagementService.getUserByUsername(username)
                .map(ApiResponse::success)
                .orElse(ApiResponse.error(404, "用户不存在"));
    }

    // ==================== 创建 ====================

    @PostMapping
    public ApiResponse<User> createUser(@RequestBody User user) {
        try {
            return ApiResponse.success(userManagementService.createUser(user));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    // ==================== 更新 ====================

    @PutMapping("/{id}")
    public ApiResponse<User> updateUser(@PathVariable String id, @RequestBody Map<String, Object> updates) {
        try {
            return ApiResponse.success(userManagementService.updateUser(id, updates));
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    @PutMapping("/{id}/role")
    public ApiResponse<User> updateRole(@PathVariable String id, @RequestBody Map<String, String> body) {
        try {
            return ApiResponse.success(userManagementService.updateUserRole(id, body.get("role")));
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    @PutMapping("/{id}/status")
    public ApiResponse<User> updateStatus(@PathVariable String id, @RequestBody Map<String, Short> body) {
        try {
            return ApiResponse.success(userManagementService.updateUserStatus(id, body.get("status")));
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    @PutMapping("/{id}/reset-password")
    public ApiResponse<Void> resetPassword(@PathVariable String id, @RequestBody Map<String, String> body) {
        try {
            userManagementService.resetPassword(id, body.get("password"));
            return ApiResponse.success(null);
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteUser(@PathVariable String id) {
        try {
            userManagementService.deleteUser(id);
            return ApiResponse.success(null);
        } catch (Exception e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }
}
