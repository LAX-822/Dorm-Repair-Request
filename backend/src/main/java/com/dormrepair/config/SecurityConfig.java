package com.dormrepair.config;

import com.dormrepair.security.AuthRateLimitFilter;
import com.dormrepair.security.CustomUserDetailsService;
import com.dormrepair.security.JwtAuthenticationFilter;
import com.dormrepair.security.RestAccessDeniedHandler;
import com.dormrepair.security.RestAuthenticationEntryPoint;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

/**
 * Spring Security 全局无状态安全配置类（对应成员 1 安全认证底座职责）。
 * <p>
 * 核心职责：
 * 1. 配置 {@link BCryptPasswordEncoder} 作为全系统密码单向加盐哈希编码器；
 * 2. 禁用 Session、表单登录与 CSRF（采用无状态 {@code Authorization: Bearer <JWT>} 令牌认证）；
 * 3. 定义公开白名单接口（登录/注册/找回密码/健康检查/注册用宿舍楼与房间查询）与受保护接口规则；
 * 4. 按顺序挂载 {@link AuthRateLimitFilter}（IP 滑动窗口防刷限流）与 {@link JwtAuthenticationFilter}（JWT 验签与状态回查）；
 * 5. 配置前后端分离场景下的 CORS 跨域白名单策略。
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    /**
     * 注册 BCrypt 密码加密器（每次哈希自动生成随机盐，抵御彩虹表撞库）。
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * 组装基于数据库用户查询与 BCrypt 密码比对的认证管理器，供登录接口调用。
     */
    @Bean
    public AuthenticationManager authenticationManager(CustomUserDetailsService userDetailsService,
                                                       PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }

    /**
     * 构建 HTTP 安全过滤器链：无状态会话 + 接口放行矩阵 + JSON 认证失败处理 + 限流与 JWT 过滤器。
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   AuthRateLimitFilter authRateLimitFilter,
                                                   JwtAuthenticationFilter jwtAuthenticationFilter,
                                                   RestAuthenticationEntryPoint authenticationEntryPoint,
                                                   RestAccessDeniedHandler accessDeniedHandler) throws Exception {
        http
                // 纯 Bearer Header 无状态接口不依赖浏览器自动携带的 Cookie，关闭 CSRF 避免阻断 REST POST/PUT
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                // 严格无状态策略：服务端绝不创建 HttpSession
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        // 放行浏览器 CORS 预检请求
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // 放行公开认证接口与系统健康探针
                        .requestMatchers("/api/auth/login", "/api/auth/register", "/api/auth/password-recovery", "/api/health", "/error").permitAll()
                        // 放行只读的启用宿舍楼与房间查询，供学生未登录注册时选择所属寝室
                        .requestMatchers(HttpMethod.GET, "/api/repairs/buildings", "/api/repairs/rooms").permitAll()
                        // 其余所有业务接口均需通过 JWT 身份认证，具体角色由 @PreAuthorize 控制
                        .anyRequest().authenticated()
                )
                .exceptionHandling(exceptions -> exceptions
                        // 未登录/Token 失效统一返回 401 JSON，权限不足统一返回 403 JSON
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                )
                // 先执行公开认证接口 IP 限流，再执行 JWT 令牌解析与用户实时状态注入
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(authRateLimitFilter, JwtAuthenticationFilter.class);

        return http.build();
    }

    /**
     * 前后端分离场景下允许开发服务器跨域访问；生产环境可通过 CORS_ALLOWED_ORIGINS 收紧。
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins}") String allowedOrigins) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of(
                "Authorization", "Content-Type", "Accept", "Origin", "X-Requested-With"));
        configuration.setExposedHeaders(List.of("Authorization"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);
        return source;
    }
}
