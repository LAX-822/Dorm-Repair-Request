package com.dormrepair.dto;

import jakarta.validation.constraints.Size;

/**
 * 管理员重置用户密码请求；未传 newPassword 时默认重置为 123456。
 */
public record ResetPasswordRequest(
        @Size(min = 6, max = 50, message = "新密码长度需在 6 到 50 位之间")
        String newPassword
) {
}
