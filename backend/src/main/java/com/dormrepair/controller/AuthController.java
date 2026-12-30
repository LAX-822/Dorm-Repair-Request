package com.dormrepair.controller;

import com.dormrepair.common.ApiResponse;
import com.dormrepair.dto.ChangePasswordRequest;
import com.dormrepair.dto.LoginRequest;
import com.dormrepair.dto.LoginResponse;
import com.dormrepair.dto.PasswordRecoveryRequest;
import com.dormrepair.dto.ProfileUpdateRequest;
import com.dormrepair.dto.StudentRegistrationRequest;
import com.dormrepair.dto.UserInfo;
import com.dormrepair.security.UserPrincipal;
import com.dormrepair.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 【代码分类】后端接口层（REST Controller）—— 成员 2 负责
 * 【核心功能】认证授权与个人中心 REST 接口，挂载 /api/auth。
 * 提供：登录签发 JWT、学生自助注册、三重身份核验找回密码、当前用户恢复、个人资料修改、自助改密与退出。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * 账号密码登录，成功后返回 JWT 与用户信息。
     */
    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.success("登录成功", authService.login(request));
    }

    @PostMapping("/register")
    public ApiResponse<UserInfo> register(@Valid @RequestBody StudentRegistrationRequest request) {
        return ApiResponse.success("学生账号注册成功", authService.registerStudent(request));
    }

    @PostMapping("/password-recovery")
    public ApiResponse<Void> requestPasswordRecovery(@Valid @RequestBody PasswordRecoveryRequest request) {
        authService.requestPasswordRecovery(request);
        return ApiResponse.success("若账号信息匹配，找回申请已提交，请联系管理员完成密码重置", null);
    }

    /**
     * 根据请求头中的 Bearer 令牌获取当前登录用户，用于刷新页面后恢复会话。
     */
    @GetMapping("/me")
    public ApiResponse<UserInfo> me() {
        return ApiResponse.success(authService.getCurrentUser());
    }

    @PutMapping("/profile")
    public ApiResponse<UserInfo> updateProfile(@Valid @RequestBody ProfileUpdateRequest request,
                                               @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("个人资料已更新", authService.updateProfile(principal, request));
    }

    @PostMapping("/change-password")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        authService.changePassword(principal, request);
        return ApiResponse.success("密码已修改", null);
    }

    /**
     * 退出登录。JWT 无状态，服务端不保存会话，由前端清除令牌。
     */
    @PostMapping("/logout")
    public ApiResponse<Void> logout() {
        return ApiResponse.success("已退出登录", null);
    }
}
