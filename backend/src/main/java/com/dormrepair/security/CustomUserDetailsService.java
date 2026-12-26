package com.dormrepair.security;

import com.dormrepair.entity.User;
import com.dormrepair.mapper.UserMapper;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * 从数据库加载登录用户，供账号密码认证和 JWT 认证过滤器共用。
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
