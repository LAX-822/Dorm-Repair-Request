package com.dormrepair.service;

import com.dormrepair.common.BusinessException;
import com.dormrepair.dto.ChangePasswordRequest;
import com.dormrepair.dto.LoginRequest;
import com.dormrepair.dto.LoginResponse;
import com.dormrepair.dto.PasswordRecoveryRequest;
import com.dormrepair.dto.ProfileUpdateRequest;
import com.dormrepair.dto.StudentRegistrationRequest;
import com.dormrepair.dto.UserInfo;
import com.dormrepair.entity.User;
import com.dormrepair.mapper.UserMapper;
import com.dormrepair.security.JwtTokenProvider;
import com.dormrepair.security.UserPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 【代码分类】后端核心业务与智能服务层 —— 成员 3 负责
 * 【核心功能】身份认证与个人中心核心业务逻辑。
 * 实现：BCrypt 72 字节边界校验、学生注册唯一性保护、多异常区分登录、三重核验找回密码（含通知去重）、
 * 个人资料修改与自助改密（改密后自动释放找回密码去重锁）。
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final AuthenticationManager authenticationManager;
    private final UserMapper userMapper;
    private final JwtTokenProvider jwtTokenProvider;
    private final PasswordEncoder passwordEncoder;
    private final NotificationService notificationService;
    private final AuditService auditService;

    public AuthService(AuthenticationManager authenticationManager,
                       UserMapper userMapper,
                       JwtTokenProvider jwtTokenProvider,
                       PasswordEncoder passwordEncoder,
                       NotificationService notificationService) {
        this(authenticationManager, userMapper, jwtTokenProvider, passwordEncoder, notificationService, null);
    }

    @Autowired
    public AuthService(AuthenticationManager authenticationManager,
                       UserMapper userMapper,
                       JwtTokenProvider jwtTokenProvider,
                       PasswordEncoder passwordEncoder,
                       NotificationService notificationService,
                       AuditService auditService) {
        this.authenticationManager = authenticationManager;
        this.userMapper = userMapper;
        this.jwtTokenProvider = jwtTokenProvider;
        this.passwordEncoder = passwordEncoder;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    public UserInfo registerStudent(StudentRegistrationRequest request) {
        String username = request.username().trim();
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessException(400, "密码 UTF-8 编码长度不能超过 72 字节");
        }
        if (userMapper.findByUsername(username) != null) {
            throw new BusinessException(409, "该账号已被注册");
        }

        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRealName(request.realName().trim());
        user.setRole("STUDENT");
        user.setPhone(blankToNull(request.phone()));
        user.setGender(0);
        user.setBuildingName(blankToNull(request.buildingName()));
        user.setRoomNo(blankToNull(request.roomNo()));
        user.setStatus(1);

        try {
            userMapper.insertUser(user);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(409, "该账号已被注册");
        }
        return UserInfo.from(user);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public LoginResponse login(LoginRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessException(401, "账号或密码错误");
        }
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

    public void requestPasswordRecovery(PasswordRecoveryRequest request) {
        User user = userMapper.findByUsername(request.username().trim());
        boolean matched = user != null
                && "STUDENT".equals(user.getRole())
                && request.realName().trim().equals(user.getRealName())
                && request.phone().trim().equals(user.getPhone());
        if (matched) {
            notificationService.notifyRole(
                    "ADMIN",
                    null,
                    "PASSWORD_RECOVERY",
                    "收到学生找回密码申请",
                    "学生 " + user.getUsername() + "（" + user.getRealName() + "）申请找回密码，请核验身份后在用户管理中重置。",
                    "PASSWORD_RECOVERY:" + user.getId()
            );
        }
    }

    @Transactional
    public void changePassword(UserPrincipal principal, ChangePasswordRequest request) {
        UserPrincipal actor = principal != null ? principal : currentPrincipal();
        if (request.currentPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessException(400, "原密码不正确");
        }
        if (request.newPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessException(400, "新密码 UTF-8 编码长度不能超过 72 字节");
        }
        User user = userMapper.findById(actor.getId());
        if (user == null) {
            throw new BusinessException(401, "账号不存在或已被删除");
        }
        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new BusinessException(400, "原密码不正确");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPassword())) {
            throw new BusinessException(400, "新密码不能与原密码相同");
        }
        userMapper.updatePassword(user.getId(), passwordEncoder.encode(request.newPassword()));
        notificationService.releaseDedupeByPrefix("PASSWORD_RECOVERY:" + user.getId() + ":");
        if (auditService != null) {
            auditService.record(actor, "USER_PASSWORD_CHANGE", "USER", user.getId(), null,
                    Map.of("passwordChanged", true));
        }
    }

    @Transactional
    public UserInfo updateProfile(UserPrincipal principal, ProfileUpdateRequest request) {
        UserPrincipal actor = principal != null ? principal : currentPrincipal();
        User user = userMapper.findById(actor.getId());
        if (user == null) {
            throw new BusinessException(401, "账号不存在或已被删除");
        }
        Map<String, Object> oldValues = profileAuditValues(user);
        user.setRealName(request.realName().trim());
        user.setPhone(blankToNull(request.phone()));
        user.setEmail(blankToNull(request.email()));
        user.setGender(request.gender() == null ? (user.getGender() == null ? 0 : user.getGender()) : request.gender());
        if ("STUDENT".equals(user.getRole())) {
            String buildingName = blankToNull(request.buildingName());
            user.setBuildingName(buildingName);
            user.setRoomNo(buildingName == null ? null : blankToNull(request.roomNo()));
        }
        userMapper.updateUser(user);
        if (auditService != null) {
            auditService.record(actor, "USER_PROFILE_UPDATE", "USER", user.getId(), oldValues, profileAuditValues(user));
        }
        User updated = userMapper.findById(user.getId());
        return UserInfo.from(updated != null ? updated : user);
    }

    private Map<String, Object> profileAuditValues(User user) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("realName", user.getRealName());
        values.put("phone", user.getPhone());
        values.put("email", user.getEmail());
        values.put("gender", user.getGender());
        values.put("buildingName", user.getBuildingName());
        values.put("roomNo", user.getRoomNo());
        return values;
    }

    public UserInfo getCurrentUser() {
        UserPrincipal principal = currentPrincipal();
        User user = userMapper.findById(principal.getId());
        if (user == null) {
            throw new BusinessException(401, "账号不存在或已被删除");
        }
        return UserInfo.from(user);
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
