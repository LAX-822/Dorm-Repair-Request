package com.dormrepair.controller;

import com.dormrepair.common.ApiResponse;
import com.dormrepair.common.BusinessException;
import com.dormrepair.entity.RepairCategory;
import com.dormrepair.entity.User;
import com.dormrepair.mapper.RepairMapper;
import com.dormrepair.mapper.UserMapper;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    private final UserMapper userMapper;
    private final RepairMapper repairMapper;
    private final PasswordEncoder passwordEncoder;

    public AdminController(UserMapper userMapper, RepairMapper repairMapper, PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.repairMapper = repairMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping("/users")
    public ApiResponse<List<User>> users() {
        return ApiResponse.success(userMapper.listUsers());
    }

    @PostMapping("/users")
    public ApiResponse<User> createUser(@RequestBody Map<String, Object> payload) {
        String username = text(payload, "username");
        String password = text(payload, "password");
        String realName = text(payload, "realName");
        String role = text(payload, "role");
        if (!List.of("ADMIN", "STUDENT", "WORKER").contains(role)) {
            throw new BusinessException(400, "角色无效");
        }
        if (username.isBlank() || password.isBlank() || realName.isBlank()) {
            throw new BusinessException(400, "账号、密码和姓名不能为空");
        }
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setRealName(realName);
        user.setRole(role);
        user.setPhone(text(payload, "phone"));
        user.setEmail(text(payload, "email"));
        user.setGender(number(payload, "gender", 0));
        user.setBuildingName(text(payload, "buildingName"));
        user.setRoomNo(text(payload, "roomNo"));
        user.setStatus(number(payload, "status", 1));
        userMapper.insertUser(user);
        user.setPassword(null);
        return ApiResponse.success("用户创建成功", user);
    }

    @PatchMapping("/users/{id}/status")
    public ApiResponse<Void> updateUserStatus(@PathVariable Long id, @RequestBody Map<String, Object> payload) {
        int status = number(payload, "status", -1);
        if (status != 0 && status != 1) throw new BusinessException(400, "账号状态无效");
        userMapper.updateStatus(id, status);
        return ApiResponse.success("账号状态已更新", null);
    }

    @GetMapping("/categories")
    public ApiResponse<List<RepairCategory>> categories() {
        return ApiResponse.success(repairMapper.listCategories());
    }

    @PostMapping("/categories")
    public ApiResponse<RepairCategory> createCategory(@RequestBody RepairCategory category) {
        if (category.getName() == null || category.getName().isBlank()) {
            throw new BusinessException(400, "分类名称不能为空");
        }
        category.setStatus(category.getStatus() == null ? 1 : category.getStatus());
        repairMapper.insertCategory(category);
        return ApiResponse.success("分类创建成功", category);
    }

    @PutMapping("/categories/{id}")
    public ApiResponse<RepairCategory> updateCategory(@PathVariable Long id, @RequestBody RepairCategory category) {
        category.setId(id);
        repairMapper.updateCategory(category);
        return ApiResponse.success("分类已更新", category);
    }

    @DeleteMapping("/categories/{id}")
    public ApiResponse<Void> deleteCategory(@PathVariable Long id) {
        repairMapper.deleteCategory(id);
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
        return ApiResponse.success(stats);
    }

    private String text(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        return value == null ? "" : String.valueOf(value);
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
}
