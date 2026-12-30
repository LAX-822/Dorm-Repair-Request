package com.dormrepair.dto;

/**
 * 【代码分类】接口层（DTO 响应数据模型）—— 成员 2 负责
 * 【核心功能】登录成功响应体，返回 JWT 令牌、令牌类型、有效期及当前用户脱敏信息。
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
