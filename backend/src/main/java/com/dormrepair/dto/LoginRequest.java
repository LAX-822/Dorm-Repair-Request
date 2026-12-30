package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【代码分类】接口层（DTO 请求参数校验）—— 成员 2 负责
 * 【核心功能】账号密码登录请求参数（校验账号与密码非空及长度上限）。
 */
public record LoginRequest(
        @NotBlank(message = "请输入账号")
        @Size(max = 50, message = "账号长度不能超过 50 个字符")
        String username,

        @NotBlank(message = "请输入密码")
        @Size(max = 100, message = "密码长度不能超过 100 个字符")
        String password
) {
}
