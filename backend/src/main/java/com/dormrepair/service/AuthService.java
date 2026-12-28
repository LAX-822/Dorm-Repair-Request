package com.dormrepair.service;

import com.dormrepair.common.BusinessException;
import com.dormrepair.dto.ChangePasswordRequest;
import com.dormrepair.dto.LoginRequest;
import com.dormrepair.dto.LoginResponse;
import com.dormrepair.dto.UserInfo;
import com.dormrepair.entity.User;
import com.dormrepair.mapper.UserMapper;
import com.dormrepair.security.JwtTokenProvider;
import com.dormrepair.security.UserPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 登录认证与当前用户信息查询。
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final AuthenticationManager authenticationManager;
    private final UserMapper userMapper;
    private final JwtTokenProvider jwtTokenProvider;
    private final PasswordEncoder passwordEncoder;

    public AuthService(AuthenticationManager authenticationManager,
                       UserMapper userMapper,
                       JwtTokenProvider jwtTokenProvider,
                       PasswordEncoder passwordEncoder) {
        this.authenticationManager = authenticationManager;
        this.userMapper = userMapper;
        this.jwtTokenProvider = jwtTokenProvider;
        this.passwordEncoder = passwordEncoder;
    }

    public LoginResponse login(LoginRequest request) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.username().trim(), request.password()));
        } catch (DisabledException ex) {
            throw new BusinessException(401, "账号已被停用，请联系管理员");
        } catch (AuthenticationServiceException ex) {
            // 例如数据库不可用；不要把系统故障误报为密码错误
            log.error("登录认证过程发生服务异常", ex);
            throw new BusinessException(503, "登录服务暂时不可用，请稍后重试");
        } catch (AuthenticationException ex) {
            // 账号不存在与密码错误统一提示，避免账号枚举
            throw new BusinessException(401, "账号或密码错误");
        }

        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        LocalDateTime loginTime = LocalDateTime.now().withNano(0);
        userMapper.updateLastLoginTime(principal.getId(), loginTime);

        User user = userMapper.findById(principal.getId());
        if (user == null) {
            throw new BusinessException(401, "账号不存在或已被删除");
        }

        String token = jwtTokenProvider.createToken(principal);
        return new LoginResponse(token, "Bearer", jwtTokenProvider.getExpirationSeconds(), UserInfo.from(user));
    }

    public UserInfo getCurrentUser() {
        UserPrincipal principal = currentPrincipal();
        User user = userMapper.findById(principal.getId());
        if (user == null) {
            throw new BusinessException(401, "账号不存在或已被删除");
        }
        return UserInfo.from(user);
    }

    public void changePassword(ChangePasswordRequest request) {
        UserPrincipal principal = currentPrincipal();
        User user = userMapper.findById(principal.getId());
        if (user == null) {
            throw new BusinessException(401, "账号不存在或已被删除");
        }
        if (!passwordEncoder.matches(request.oldPassword(), user.getPassword())) {
            throw new BusinessException(400, "原密码不正确");
        }
        if (request.oldPassword().equals(request.newPassword())) {
            throw new BusinessException(400, "新密码不能与原密码相同");
        }
        userMapper.updatePassword(user.getId(), passwordEncoder.encode(request.newPassword()));
    }

    private UserPrincipal currentPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new BusinessException(401, "登录状态已失效，请重新登录");
        }
        return principal;
    }
}
