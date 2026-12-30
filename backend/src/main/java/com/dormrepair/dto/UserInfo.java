package com.dormrepair.dto;

import com.dormrepair.entity.User;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;

/**
 * 【代码分类】接口层（DTO 响应数据模型）—— 成员 2 负责
 * 【核心功能】返回给前端的脱敏用户信息结构（过滤密码等敏感字段，附带中文角色名称与格式化时间）。
 */
public record UserInfo(
        Long id,
        String username,
        String realName,
        String role,
        String roleName,
        String phone,
        String email,
        Integer gender,
        String buildingName,
        String roomNo,
        Integer status,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        LocalDateTime lastLoginTime,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        LocalDateTime createTime
) {

    public static UserInfo from(User user) {
        return new UserInfo(
                user.getId(),
                user.getUsername(),
                user.getRealName(),
                user.getRole(),
                roleName(user.getRole()),
                user.getPhone(),
                user.getEmail(),
                user.getGender(),
                user.getBuildingName(),
                user.getRoomNo(),
                user.getStatus(),
                user.getLastLoginTime(),
                user.getCreateTime()
        );
    }

    public static String roleName(String role) {
        if (role == null) {
            return "未知角色";
        }
        return switch (role) {
            case "ADMIN" -> "管理员";
            case "STUDENT" -> "学生";
            case "WORKER" -> "维修员";
            default -> role;
        };
    }
}
