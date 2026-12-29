package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 登录用户自助修改本人密码请求。
 */
public record ChangePasswordRequest(
        @NotBlank(message = "请输入原密码")
        @Size(max = 100, message = "原密码长度不能超过 100 个字符")
        String currentPassword,

        @NotBlank(message = "请输入新密码")
        @Size(min = 6, max = 72, message = "新密码长度需为 6 到 72 位")
        String newPassword
) {
}
