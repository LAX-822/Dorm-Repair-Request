package com.dormrepair.controller;

import com.dormrepair.common.ApiResponse;
import com.dormrepair.common.BusinessException;
import com.dormrepair.dto.ResetPasswordRequest;
import com.dormrepair.dto.UserCreateRequest;
import com.dormrepair.dto.UserUpdateRequest;
import com.dormrepair.entity.RepairCategory;
import com.dormrepair.entity.User;
import com.dormrepair.mapper.RepairMapper;
import com.dormrepair.mapper.UserMapper;
import com.dormrepair.security.UserPrincipal;
import com.dormrepair.service.RepairService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final UserMapper userMapper;
    private final RepairMapper repairMapper;
    private final RepairService repairService;
    private final PasswordEncoder passwordEncoder;

    public AdminController(UserMapper userMapper,
                           RepairMapper repairMapper,
                           RepairService repairService,
                           PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.repairMapper = repairMapper;
        this.repairService = repairService;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping("/users")
    public ApiResponse<List<User>> users() {
        return ApiResponse.success(userMapper.listUsers());
    }

    @PostMapping("/users")
    public ApiResponse<User> createUser(@Valid @RequestBody UserCreateRequest request) {
        String username = request.getUsername().trim();
        if (userMapper.findByUsername(username) != null) {
            throw new BusinessException(409, "账号已存在");
        }
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRealName(request.getRealName().trim());
        user.setRole(request.getRole());
        user.setPhone(trimToNull(request.getPhone()));
        user.setEmail(trimToNull(request.getEmail()));
        user.setGender(request.getGender() == null ? 0 : request.getGender());
        user.setBuildingName(trimToNull(request.getBuildingName()));
        user.setRoomNo(trimToNull(request.getRoomNo()));
        user.setStatus(request.getStatus() == null ? 1 : request.getStatus());
        userMapper.insertUser(user);
        user.setPassword(null);
        return ApiResponse.success("用户创建成功", user);
    }

    @PatchMapping("/users/{id}/status")
    public ApiResponse<Void> updateUserStatus(@PathVariable Long id,
                                              @RequestBody Map<String, Object> payload,
                                              @AuthenticationPrincipal UserPrincipal principal) {
        int status = number(payload, "status", -1);
        if (status != 0 && status != 1) {
            throw new BusinessException(400, "账号状态无效");
        }
        User target = userMapper.findById(id);
        if (target == null) {
            throw new BusinessException(404, "用户不存在");
        }
        if (principal.getId().equals(id) && status == 0) {
            throw new BusinessException(400, "不能停用当前登录账号");
        }
        userMapper.updateStatus(id, status);
        return ApiResponse.success("账号状态已更新", null);
    }

    @PutMapping("/users/{id}")
    public ApiResponse<User> updateUser(@PathVariable Long id,
                                        @Valid @RequestBody UserUpdateRequest request,
                                        @AuthenticationPrincipal UserPrincipal principal) {
        User existing = userMapper.findById(id);
        if (existing == null) {
            throw new BusinessException(404, "用户不存在");
        }
        if (principal.getId().equals(id) && !"ADMIN".equals(request.getRole())) {
            throw new BusinessException(400, "不能修改当前登录管理员自己的角色");
        }
        existing.setRealName(request.getRealName().trim());
        existing.setRole(request.getRole());
        existing.setPhone(trimToNull(request.getPhone()));
        existing.setEmail(trimToNull(request.getEmail()));
        existing.setGender(request.getGender() == null ? existing.getGender() : request.getGender());
        existing.setBuildingName("STUDENT".equals(request.getRole()) ? trimToNull(request.getBuildingName()) : null);
        existing.setRoomNo("STUDENT".equals(request.getRole()) ? trimToNull(request.getRoomNo()) : null);
        userMapper.updateUser(existing);
        User updated = userMapper.findById(id);
        updated.setPassword(null);
        return ApiResponse.success("用户信息已更新", updated);
    }

    @PostMapping("/users/{id}/reset-password")
    public ApiResponse<Void> resetUserPassword(@PathVariable Long id,
                                               @Valid @RequestBody(required = false) ResetPasswordRequest request) {
        User existing = userMapper.findById(id);
        if (existing == null) {
            throw new BusinessException(404, "用户不存在");
        }
        String rawPassword = request == null ? null : trimToNull(request.newPassword());
        if (rawPassword == null) {
            rawPassword = "123456";
        }
        if (rawPassword.length() < 6 || rawPassword.length() > 50) {
            throw new BusinessException(400, "新密码长度需在 6 到 50 位之间");
        }
        userMapper.updatePassword(id, passwordEncoder.encode(rawPassword));
        return ApiResponse.success("密码已重置", null);
    }

    @GetMapping("/categories")
    public ApiResponse<List<RepairCategory>> categories() {
        return ApiResponse.success(repairService.listAllCategories());
    }

    @PostMapping("/categories")
    public ApiResponse<RepairCategory> createCategory(@Valid @RequestBody RepairCategory category) {
        return ApiResponse.success("分类创建成功", repairService.createCategory(category));
    }

    @PutMapping("/categories/{id}")
    public ApiResponse<RepairCategory> updateCategory(@PathVariable Long id,
                                                      @Valid @RequestBody RepairCategory category) {
        return ApiResponse.success("分类已更新", repairService.updateCategory(id, category));
    }

    @DeleteMapping("/categories/{id}")
    public ApiResponse<Void> deleteCategory(@PathVariable Long id) {
        repairService.deleteCategory(id);
        return ApiResponse.success("分类已删除", null);
    }

    @GetMapping("/stats")
    public ApiResponse<Map<String, Long>> stats() {
        Map<String, Long> stats = new LinkedHashMap<>();
        stats.put("users", (long) userMapper.listUsers().size());
        stats.put("workers", repairMapper.listWorkers().stream().count());
        stats.put("orders", repairMapper.countAll());
        stats.put("submitted", repairMapper.countAllByStatus("SUBMITTED"));
        stats.put("assigned", repairMapper.countAllByStatus("ASSIGNED"));
        stats.put("processing", repairMapper.countAllByStatus("PROCESSING"));
        stats.put("completed", repairMapper.countAllByStatus("COMPLETED"));
        stats.put("cancelled", repairMapper.countAllByStatus("CANCELLED"));
        return ApiResponse.success(stats);
    }

    private int number(Map<String, Object> payload, String key, int defaultValue) {
        Object value = payload.get(key);
        if (value == null) return defaultValue;
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
