package com.dormrepair.security;

import com.dormrepair.common.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 公开认证接口（登录、注册、找回密码）的轻量时间窗口限流过滤器（对应成员 1 安全防护职责）。
 * <p>
 * 设计目的：
 * 1. 按 {@code 客户端IP + 接口路径} 统计 60 秒窗口内的请求次数（默认上限 60 次/分钟），抵御密码暴力破解、批量刷号与找回密码轰炸；
 * 2. 超限时直接短路拦截并返回 HTTP 429 JSON，避免消耗后续 BCrypt 哈希或数据库连接资源；
 * 3. 当追踪键数量超过 {@code MAX_TRACKED_KEYS (4096)} 时主动驱逐已过期的时间窗口，防止高基数伪造 IP 耗尽 JVM 内存。
 */
@Component
public class AuthRateLimitFilter extends OncePerRequestFilter {

    /** 受限流保护的三个公开 POST 认证接口路径集合 */
    private static final Set<String> PROTECTED_PATHS = Set.of(
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/password-recovery"
    );
    /** 统计时间窗口长度：60 秒 */
    private static final long WINDOW_MS = 60_000L;
    /** 内存中保留的最大 IP+路径键阈值，超出时触发过期清理 */
    private static final int MAX_TRACKED_KEYS = 4096;

    private final ObjectMapper objectMapper;
    private final int maxRequestsPerMinute;
    private final ConcurrentHashMap<String, WindowCounter> counters = new ConcurrentHashMap<>();

    public AuthRateLimitFilter(
            ObjectMapper objectMapper,
            @Value("${app.rate-limit.auth-per-minute:60}") int maxRequestsPerMinute
    ) {
        this.objectMapper = objectMapper;
        this.maxRequestsPerMinute = maxRequestsPerMinute;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (maxRequestsPerMinute <= 0 || !"POST".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getServletPath();
        if (path == null || path.isEmpty()) {
            path = request.getRequestURI();
        }
        return !PROTECTED_PATHS.contains(path);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        long now = System.currentTimeMillis();
        if (counters.size() > MAX_TRACKED_KEYS) {
            counters.entrySet().removeIf(entry -> now - entry.getValue().windowStart >= WINDOW_MS);
        }

        String path = request.getServletPath();
        if (path == null || path.isEmpty()) {
            path = request.getRequestURI();
        }
        String clientIp = request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
        String key = clientIp + ":" + path;

        WindowCounter counter = counters.compute(key, (k, existing) -> {
            if (existing == null || now - existing.windowStart >= WINDOW_MS) {
                return new WindowCounter(now, 1);
            }
            existing.count.incrementAndGet();
            return existing;
        });

        if (counter.count.get() > maxRequestsPerMinute) {
            response.setStatus(429);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            objectMapper.writeValue(response.getWriter(),
                    ApiResponse.error(429, "请求过于频繁，请稍后再试"));
            return;
        }

        filterChain.doFilter(request, response);
    }

    private static final class WindowCounter {
        private final long windowStart;
        private final AtomicInteger count;

        private WindowCounter(long windowStart, int initialCount) {
            this.windowStart = windowStart;
            this.count = new AtomicInteger(initialCount);
        }
    }
}
