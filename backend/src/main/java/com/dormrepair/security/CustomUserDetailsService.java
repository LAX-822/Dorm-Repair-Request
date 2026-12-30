package com.dormrepair.security;

import com.dormrepair.entity.User;
import com.dormrepair.mapper.UserMapper;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Spring Security 用户信息加载服务（对应成员 1 认证授权职责）。
 * <p>
 * 同时服务于两处核心流程：
 * 1. 登录时由 {@code DaoAuthenticationProvider} 调用，加载数据库中的 BCrypt 密码密文与启用状态进行比对；
 * 2. 每次 API 请求时由 {@link JwtAuthenticationFilter} 调用，回查用户最新启用状态与角色，实现账号停用即时踢下线。
 */
@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserMapper userMapper;

    public CustomUserDetailsService(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userMapper.findByUsername(username);
        if (user == null) {
            // 统一由 DaoAuthenticationProvider 转换为“账号或密码错误”，避免暴露账号是否存在
            throw new UsernameNotFoundException("账号或密码错误");
        }
        return new UserPrincipal(user);
    }
}
