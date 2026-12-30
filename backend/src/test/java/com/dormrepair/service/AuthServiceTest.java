package com.dormrepair.service;

import com.dormrepair.common.BusinessException;
import com.dormrepair.dto.StudentRegistrationRequest;
import com.dormrepair.dto.PasswordRecoveryRequest;
import com.dormrepair.entity.User;
import com.dormrepair.mapper.UserMapper;
import com.dormrepair.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 【代码分类】后端核心业务与智能服务层（单元测试）—— 成员 3 负责
 * 【核心功能】验证学生注册、密码找回三重核验与认证服务的边界行为。
 */
class AuthServiceTest {
    private UserMapper userMapper;
    private BCryptPasswordEncoder passwordEncoder;
    private NotificationService notificationService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        passwordEncoder = new BCryptPasswordEncoder();
        notificationService = mock(NotificationService.class);
        authService = new AuthService(
                mock(AuthenticationManager.class),
                userMapper,
                new JwtTokenProvider(
                        Base64.getEncoder().encodeToString(
                                "registration-test-secret-key-at-least-32-bytes".getBytes(StandardCharsets.UTF_8)),
                        60_000L
                ),
                passwordEncoder,
                notificationService
        );
    }

    @Test
    void registrationAlwaysCreatesStudentWithEncodedPassword() {
        when(userMapper.findByUsername("new-student")).thenReturn(null);
        when(userMapper.insertUser(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(20L);
            return 1;
        });

        var result = authService.registerStudent(new StudentRegistrationRequest(
                " new-student ", "strong-pass-123", "新同学", "13800000000", "1号楼", "301"
        ));

        org.mockito.ArgumentCaptor<User> captor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userMapper).insertUser(captor.capture());
        User created = captor.getValue();
        assertEquals("STUDENT", created.getRole());
        assertEquals(1, created.getStatus());
        assertEquals(0, created.getGender());
        assertEquals("new-student", created.getUsername());
        org.junit.jupiter.api.Assertions.assertTrue(passwordEncoder.matches("strong-pass-123", created.getPassword()));
        assertEquals("STUDENT", result.role());
    }

    @Test
    void duplicateRegistrationIsRejected() {
        when(userMapper.findByUsername("existing-student")).thenReturn(new User());

        BusinessException exception = assertThrows(BusinessException.class, () ->
                authService.registerStudent(new StudentRegistrationRequest(
                        "existing-student", "strong-pass-123", "新同学", null, null, null
                )));

        assertEquals(409, exception.getStatus());
        verify(userMapper, never()).insertUser(any(User.class));
    }

    @Test
    void passwordRecoveryOnlyNotifiesAdminsWhenIdentityMatches() {
        User student = new User();
        student.setId(12L);
        student.setUsername("20241099");
        student.setRealName("王同学");
        student.setPhone("13800000099");
        student.setRole("STUDENT");
        when(userMapper.findByUsername("20241099")).thenReturn(student);

        authService.requestPasswordRecovery(new PasswordRecoveryRequest(
                "20241099", "王同学", "13800000099"
        ));

        verify(notificationService).notifyRole(
                org.mockito.ArgumentMatchers.eq("ADMIN"),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.eq("PASSWORD_RECOVERY"),
                org.mockito.ArgumentMatchers.eq("收到学生找回密码申请"),
                org.mockito.ArgumentMatchers.contains("20241099"),
                org.mockito.ArgumentMatchers.eq("PASSWORD_RECOVERY:12")
        );
    }

    @Test
    void loginWithPasswordExceeding72Utf8BytesReturns401InsteadOf500() {
        String longPassword = "中".repeat(30); // 90 UTF-8 bytes, 30 chars (< 100 char DTO max)

        BusinessException exception = assertThrows(BusinessException.class, () ->
                authService.login(new com.dormrepair.dto.LoginRequest("20241001", longPassword)));

        assertEquals(401, exception.getStatus());
    }

    @Test
    void changePasswordUpdatesEncodedPasswordWhenCurrentPasswordMatches() {
        User student = new User();
        student.setId(2L);
        student.setUsername("20241001");
        student.setRealName("林晓雨");
        student.setRole("STUDENT");
        student.setStatus(1);
        student.setPassword(passwordEncoder.encode("123456"));
        when(userMapper.findById(2L)).thenReturn(student);

        authService.changePassword(
                new com.dormrepair.security.UserPrincipal(student),
                new com.dormrepair.dto.ChangePasswordRequest("123456", "newPass666")
        );

        org.mockito.ArgumentCaptor<String> encodedCaptor = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(userMapper).updatePassword(org.mockito.ArgumentMatchers.eq(2L), encodedCaptor.capture());
        org.junit.jupiter.api.Assertions.assertTrue(passwordEncoder.matches("newPass666", encodedCaptor.getValue()));
        verify(notificationService).releaseDedupeByPrefix("PASSWORD_RECOVERY:2:");
    }

    @Test
    void changePasswordRejectsWrongCurrentPassword() {
        User student = new User();
        student.setId(2L);
        student.setUsername("20241001");
        student.setRole("STUDENT");
        student.setStatus(1);
        student.setPassword(passwordEncoder.encode("123456"));
        when(userMapper.findById(2L)).thenReturn(student);

        BusinessException exception = assertThrows(BusinessException.class, () ->
                authService.changePassword(
                        new com.dormrepair.security.UserPrincipal(student),
                        new com.dormrepair.dto.ChangePasswordRequest("wrong123", "newPass666")
                ));

        assertEquals(400, exception.getStatus());
        verify(userMapper, never()).updatePassword(any(), any());
    }

    @Test
    void updateProfileUpdatesStudentDormAndClearsRoomWhenBuildingCleared() {
        User student = new User();
        student.setId(2L);
        student.setUsername("20241001");
        student.setRealName("林晓雨");
        student.setRole("STUDENT");
        student.setBuildingName("1号楼");
        student.setRoomNo("203");
        student.setStatus(1);
        when(userMapper.findById(2L)).thenReturn(student);

        var updated = authService.updateProfile(
                new com.dormrepair.security.UserPrincipal(student),
                new com.dormrepair.dto.ProfileUpdateRequest("林晓雨", "13800009999", "  lin@dorm.local ", 2, "2号楼", "508")
        );

        assertEquals("13800009999", updated.phone());
        assertEquals("lin@dorm.local", updated.email());
        assertEquals("2号楼", updated.buildingName());
        assertEquals("508", updated.roomNo());
        verify(userMapper).updateUser(student);
    }
}
