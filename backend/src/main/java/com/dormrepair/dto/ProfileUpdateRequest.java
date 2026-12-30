package com.dormrepair.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【代码分类】接口层（DTO 请求参数校验）—— 成员 2 负责
 * 【核心功能】登录用户自助修改本人基础资料请求参数（姓名、手机号、邮箱、性别与宿舍信息）。
 */
public record ProfileUpdateRequest(
        @NotBlank(message = "姓名不能为空")
        @Size(max = 50, message = "姓名长度不能超过 50 个字符")
        String realName,

        @Size(max = 20, message = "手机号长度不能超过 20 个字符")
        String phone,

        @Email(message = "邮箱格式不正确")
        @Size(max = 100, message = "邮箱长度不能超过 100 个字符")
        String email,

        @Min(value = 0, message = "性别参数无效")
        @Max(value = 2, message = "性别参数无效")
        Integer gender,

        @Size(max = 50, message = "宿舍楼名称不能超过 50 个字符")
        String buildingName,

        @Size(max = 20, message = "房间号不能超过 20 个字符")
        String roomNo
) {
    public ProfileUpdateRequest {
        email = (email == null || email.isBlank()) ? null : email.trim();
    }
}
