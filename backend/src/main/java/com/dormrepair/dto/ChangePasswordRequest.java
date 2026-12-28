package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 当前登录用户修改密码请求。
 */
public record ChangePasswordRequest(
        @NotBlank(message = "请输入原密码")
        @Size(max = 100, message = "原密码长度超出限制")
        String oldPassword,

        @NotBlank(message = "请输入新密码")
        @Size(min = 6, max = 50, message = "新密码长度需在 6 到 50 位之间")
        String newPassword
) {
}
