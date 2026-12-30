package com.dormrepair.security;

import com.dormrepair.entity.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * Spring Security 认证上下文中的当前登录用户主体对象（对应成员 1 认证授权职责）。
 * <p>
 * 封装数据库 {@link User} 实体的核心身份属性（主键 ID、账号、真实姓名、角色及启用状态），
 * 并将业务角色映射为 {@code ROLE_ADMIN / ROLE_STUDENT / ROLE_WORKER} 权限标识供 {@code @PreAuthorize} 校验。
 */
public class UserPrincipal implements UserDetails {

    private final Long id;
    private final String username;
    private final String password;
    private final String realName;
    private final String role;
    private final boolean enabled;

    public UserPrincipal(User user) {
        this.id = user.getId();
        this.username = user.getUsername();
        this.password = user.getPassword();
        this.realName = user.getRealName();
        this.role = user.getRole();
        this.enabled = Integer.valueOf(1).equals(user.getStatus());
    }

    public Long getId() {
        return id;
    }

    public String getRealName() {
        return realName;
    }

    public String getRole() {
        return role;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
