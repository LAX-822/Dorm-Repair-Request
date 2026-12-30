package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【代码分类】接口层（DTO 请求参数校验）—— 成员 2 负责
 * 【核心功能】学生找回密码三重核验请求参数（校验学号、真实姓名与注册手机号）。
 */
public record PasswordRecoveryRequest(
        @NotBlank(message = "请输入学号")
        @Size(max = 50, message = "学号长度不能超过 50 个字符")
        String username,
        @NotBlank(message = "请输入真实姓名")
        @Size(max = 50, message = "姓名长度不能超过 50 个字符")
        String realName,
        @NotBlank(message = "请输入注册手机号")
        @Size(max = 20, message = "手机号长度不能超过 20 个字符")
        String phone
) { }
