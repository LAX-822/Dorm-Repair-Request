package com.dormrepair.security;

import com.dormrepair.entity.User;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 【代码分类】总体架构与安全统筹（单元测试）—— 成员 1（组长）负责
 * 【核心功能】JWT 签发与校验的基础单元测试，不依赖数据库或 Spring 容器。
 */
class JwtTokenProviderTest {

    private static final String SECRET = Base64.getEncoder().encodeToString(
            "dorm-repair-request-test-secret-key-2026-0123456789".getBytes(StandardCharsets.UTF_8));

    private final JwtTokenProvider tokenProvider = new JwtTokenProvider(SECRET, 60_000L);

    @Test
    void shouldCreateAndParseToken() {
        String token = tokenProvider.createToken(principal());

        assertEquals("20241001", tokenProvider.parseUsername(token));
        assertEquals(60, tokenProvider.getExpirationSeconds());
    }

    @Test
    void shouldRejectTamperedToken() {
        String token = tokenProvider.createToken(principal());
        String tampered = token.substring(0, token.length() - 2) + "xx";

        assertNull(tokenProvider.parseUsername(tampered));
    }

    @Test
    void shouldRejectExpiredToken() {
        JwtTokenProvider expiredProvider = new JwtTokenProvider(SECRET, -1_000L);
        String expiredToken = expiredProvider.createToken(principal());

        assertNull(tokenProvider.parseUsername(expiredToken));
    }

    @Test
    void shouldRejectMalformedToken() {
        assertNull(tokenProvider.parseUsername("not-a-jwt"));
    }

    private UserPrincipal principal() {
        User user = new User();
        user.setId(2L);
        user.setUsername("20241001");
        user.setPassword("$2a$10$not-used-in-this-test");
        user.setRealName("林晓雨");
        user.setRole("STUDENT");
        user.setStatus(1);
        return new UserPrincipal(user);
    }
}
