package com.dormrepair.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;

/**
 * JWT 令牌签发与验签解析组件（对应成员 1 认证授权职责）。
 * <p>
 * 安全约束：
 * 签名密钥从 {@code app.jwt.secret} 读取，强制校验为合法 Base64 编码且解码后不少于 32 字节（256 位），
 * 满足 HMAC-SHA256（HS256）算法的密码学强度要求。
 */
@Component
public class JwtTokenProvider {

    private final SecretKey key;
    private final long expirationMs;

    public JwtTokenProvider(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration-ms}") long expirationMs
    ) {
        byte[] keyBytes;
        try {
            keyBytes = Decoders.BASE64.decode(secret);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("app.jwt.secret 必须是合法的 Base64 字符串", ex);
        }
        if (keyBytes.length < 32) {
            throw new IllegalArgumentException("app.jwt.secret 解码后至少需要 32 字节（256 位）");
        }
        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.expirationMs = expirationMs;
    }

    /**
     * 生成只包含必要声明（用户名、用户 id、角色）的访问令牌。
     */
    public String createToken(UserPrincipal principal) {
        Date now = new Date();
        Date expiration = new Date(now.getTime() + expirationMs);
        return Jwts.builder()
                .subject(principal.getUsername())
                .claim("uid", principal.getId())
                .claim("role", principal.getRole())
                .issuedAt(now)
                .expiration(expiration)
                .signWith(key)
                .compact();
    }

    /**
     * 校验签名和有效期并返回用户名；令牌无效时返回 null。
     */
    public String parseUsername(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return claims.getSubject();
        } catch (JwtException | IllegalArgumentException ex) {
            return null;
        }
    }

    public long getExpirationSeconds() {
        return expirationMs / 1000;
    }
}
