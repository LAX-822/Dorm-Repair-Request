package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【代码分类】接口层（DTO 请求参数校验）—— 成员 2 负责
 * 【核心功能】管理员重置用户密码请求参数（校验新密码 6~72 位长度约束）。
 */
public record PasswordResetRequest(
        @NotBlank(message = "请输入新密码")
        @Size(min = 6, max = 72, message = "密码长度需为 6 到 72 位")
        String password
) { }
