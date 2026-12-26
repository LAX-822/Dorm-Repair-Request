package com.dormrepair.dto;

/**
 * 登录成功响应。
 *
 * @param token     JWT 访问令牌
 * @param tokenType 令牌类型，固定为 Bearer
 * @param expiresIn 有效期（秒）
 * @param user      当前登录用户信息
 */
public record LoginResponse(
        String token,
        String tokenType,
        long expiresIn,
        UserInfo user
) {
}
