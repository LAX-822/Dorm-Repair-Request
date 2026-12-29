package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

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
