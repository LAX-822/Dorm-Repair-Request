package com.dormrepair.service;

import com.dormrepair.common.BusinessException;
import com.dormrepair.dto.StudentRegistrationRequest;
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

class AuthServiceTest {
    private UserMapper userMapper;
    private BCryptPasswordEncoder passwordEncoder;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        passwordEncoder = new BCryptPasswordEncoder();
        authService = new AuthService(
                mock(AuthenticationManager.class),
                userMapper,
                new JwtTokenProvider(
                        Base64.getEncoder().encodeToString(
                                "registration-test-secret-key-at-least-32-bytes".getBytes(StandardCharsets.UTF_8)),
                        60_000L
                ),
                passwordEncoder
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
}
