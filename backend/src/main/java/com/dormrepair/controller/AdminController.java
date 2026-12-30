package com.dormrepair.controller;

import com.dormrepair.common.ApiResponse;
import com.dormrepair.common.BusinessException;
import com.dormrepair.dto.UserCreateRequest;
import com.dormrepair.dto.UserUpdateRequest;
import com.dormrepair.dto.PasswordResetRequest;
import com.dormrepair.entity.RepairCategory;
import com.dormrepair.entity.User;
import com.dormrepair.mapper.RepairMapper;
import com.dormrepair.mapper.UserMapper;
import com.dormrepair.security.UserPrincipal;
import com.dormrepair.service.NotificationService;
import com.dormrepair.service.RepairService;
import com.dormrepair.service.AuditService;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 【代码分类】后端接口层（REST Controller）—— 成员 2 负责
 * 【核心功能】管理员后台治理接口，统一挂载 /api/admin，强制要求 ADMIN 角色。
 * 提供：用户增查改与状态/密码重置、报修分类增删改查、不可变操作审计查询、维修员绩效看板与全局统计。
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final UserMapper userMapper;
    private final RepairMapper repairMapper;
    private final RepairService repairService;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public AdminController(UserMapper userMapper,
                           RepairMapper repairMapper,
                           RepairService repairService,
                           PasswordEncoder passwordEncoder,
                           AuditService auditService,
                           NotificationService notificationService) {
        this.userMapper = userMapper;
        this.repairMapper = repairMapper;
        this.repairService = repairService;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    @GetMapping("/users")
    public ApiResponse<List<User>> users() {
        return ApiResponse.success(userMapper.listUsers());
    }

    @PostMapping("/users")
    @Transactional
    public ApiResponse<User> createUser(@Valid @RequestBody UserCreateRequest request,
                                        @AuthenticationPrincipal UserPrincipal principal) {
        String username = request.getUsername().trim();
        if (request.getPassword().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new BusinessException(400, "密码 UTF-8 编码长度不能超过 72 字节");
        }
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
        auditService.record(principal, "USER_CREATE", "USER", user.getId(), null, userAuditValues(user));
        user.setPassword(null);
        return ApiResponse.success("用户创建成功", user);
    }

    @PatchMapping("/users/{id}/status")
    @Transactional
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
        if (target.getStatus() == 1 && status == 0 && "ADMIN".equals(target.getRole())
                && userMapper.countActiveByRole("ADMIN") <= 1) {
            throw new BusinessException(400, "不能停用最后一个管理员账号");
        }
        if (target.getStatus() == 1 && status == 0 && "WORKER".equals(target.getRole())) {
            long activeOrders = repairMapper.countActiveOrdersByWorker(id);
            if (activeOrders > 0) {
                throw new BusinessException(400, "该维修员仍有 " + activeOrders + " 条未完成工单，请先改派或处理完成后再停用");
            }
        }
        userMapper.updateStatus(id, status);
        auditService.record(principal, "USER_STATUS", "USER", id,
                Map.of("status", target.getStatus()), Map.of("status", status));
        return ApiResponse.success("账号状态已更新", null);
    }

    @PutMapping("/users/{id}")
    @Transactional
    public ApiResponse<User> updateUser(@PathVariable Long id,
                                        @Valid @RequestBody UserUpdateRequest request,
                                        @AuthenticationPrincipal UserPrincipal principal) {
        User user = userMapper.findById(id);
        if (user == null) throw new BusinessException(404, "用户不存在");
        String nextRole = request.role() == null ? user.getRole() : request.role();
        if (principal.getId().equals(id) && !nextRole.equals(user.getRole())) {
            throw new BusinessException(400, "不能修改自己的角色");
        }
        if ("ADMIN".equals(user.getRole()) && !"ADMIN".equals(nextRole)
                && Integer.valueOf(1).equals(user.getStatus())
                && userMapper.countActiveByRole("ADMIN") <= 1) {
            throw new BusinessException(400, "不能移除最后一个管理员账号");
        }
        if ("WORKER".equals(user.getRole()) && !"WORKER".equals(nextRole)) {
            long activeOrders = repairMapper.countActiveOrdersByWorker(id);
            if (activeOrders > 0) {
                throw new BusinessException(400, "该维修员仍有 " + activeOrders + " 条未完成工单，请先改派或处理完成后再变更角色");
            }
        }
        var oldValues = userAuditValues(user);
        user.setRealName(request.realName().trim());
        user.setRole(nextRole);
        user.setPhone(trimToNull(request.phone()));
        user.setEmail(trimToNull(request.email()));
        user.setGender(request.gender() == null ? user.getGender() : request.gender());
        user.setBuildingName(trimToNull(request.buildingName()));
        user.setRoomNo(trimToNull(request.roomNo()));
        userMapper.updateUser(user);
        auditService.record(principal, "USER_UPDATE", "USER", id, oldValues, userAuditValues(user));
        user.setPassword(null);
        return ApiResponse.success("用户资料已更新", user);
    }

    @PatchMapping("/users/{id}/password")
    @Transactional
    public ApiResponse<Void> resetUserPassword(@PathVariable Long id,
                                               @Valid @RequestBody PasswordResetRequest request,
                                               @AuthenticationPrincipal UserPrincipal principal) {
        User user = userMapper.findById(id);
        if (user == null) throw new BusinessException(404, "用户不存在");
        if (request.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new BusinessException(400, "密码 UTF-8 编码长度不能超过 72 字节");
        }
        userMapper.updatePassword(id, passwordEncoder.encode(request.password()));
        notificationService.releaseDedupeByPrefix("PASSWORD_RECOVERY:" + id + ":");
        auditService.record(principal, "USER_PASSWORD_RESET", "USER", id, null, Map.of("passwordReset", true));
        return ApiResponse.success("密码已重置", null);
    }

    @GetMapping("/categories")
    public ApiResponse<List<RepairCategory>> categories() {
        return ApiResponse.success(repairService.listAllCategories());
    }

    @PostMapping("/categories")
    @Transactional
    public ApiResponse<RepairCategory> createCategory(@Valid @RequestBody RepairCategory category,
                                                       @AuthenticationPrincipal UserPrincipal principal) {
        RepairCategory created = repairService.createCategory(category);
        auditService.record(principal, "CATEGORY_CREATE", "CATEGORY", created.getId(), null, created);
        return ApiResponse.success("分类创建成功", created);
    }

    @PutMapping("/categories/{id}")
    @Transactional
    public ApiResponse<RepairCategory> updateCategory(@PathVariable Long id,
                                                      @Valid @RequestBody RepairCategory category,
                                                      @AuthenticationPrincipal UserPrincipal principal) {
        RepairCategory old = repairMapper.findCategoryById(id);
        RepairCategory updated = repairService.updateCategory(id, category);
        auditService.record(principal, "CATEGORY_UPDATE", "CATEGORY", id, old, updated);
        return ApiResponse.success("分类已更新", updated);
    }

    @DeleteMapping("/categories/{id}")
    @Transactional
    public ApiResponse<Void> deleteCategory(@PathVariable Long id,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        RepairCategory old = repairMapper.findCategoryById(id);
        repairService.deleteCategory(id);
        auditService.record(principal, "CATEGORY_DELETE", "CATEGORY", id, old, null);
        return ApiResponse.success("分类已删除", null);
    }

    @GetMapping("/audit-events")
    public ApiResponse<List<Map<String, Object>>> auditEvents(
            @RequestParam(defaultValue = "100") int limit) {
        return ApiResponse.success(auditService.listRecent(limit));
    }

    @GetMapping("/worker-stats")
    public ApiResponse<List<Map<String, Object>>> workerStats() {
        return ApiResponse.success(repairMapper.listWorkerPerformance(false));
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

    private Map<String, Object> userAuditValues(User user) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("username", user.getUsername());
        values.put("realName", user.getRealName());
        values.put("role", user.getRole());
        values.put("phone", user.getPhone());
        values.put("email", user.getEmail());
        values.put("gender", user.getGender());
        values.put("buildingName", user.getBuildingName());
        values.put("roomNo", user.getRoomNo());
        values.put("status", user.getStatus());
        return values;
    }
}
