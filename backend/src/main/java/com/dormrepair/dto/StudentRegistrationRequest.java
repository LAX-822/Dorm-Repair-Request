package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 【代码分类】接口层（DTO 请求参数校验）—— 成员 2 负责
 * 【核心功能】学生自助注册请求参数（校验学号格式、密码 6~72 位、真实姓名、手机号及宿舍信息）。
 */
public record StudentRegistrationRequest(
        @NotBlank(message = "请输入学号")
        @Pattern(regexp = "^[A-Za-z0-9._@-]{3,50}$", message = "账号仅支持 3 到 50 位字母、数字及 . _ @ -")
        String username,
        @NotBlank(message = "请输入密码")
        @Size(min = 6, max = 72, message = "密码长度需为 6 到 72 位")
        String password,
        @NotBlank(message = "请输入真实姓名")
        @Size(max = 50, message = "姓名长度不能超过 50 个字符")
        String realName,
        @Size(max = 20, message = "手机号长度不能超过 20 个字符")
        String phone,
        @Size(max = 50, message = "宿舍楼名称不能超过 50 个字符")
        String buildingName,
        @Size(max = 20, message = "房间号长度不能超过 20 个字符")
        String roomNo
) {
}
