package com.dormrepair.controller;

import com.dormrepair.common.BusinessException;
import com.dormrepair.dto.ResetPasswordRequest;
import com.dormrepair.dto.UserUpdateRequest;
import com.dormrepair.entity.User;
import com.dormrepair.mapper.RepairMapper;
import com.dormrepair.mapper.UserMapper;
import com.dormrepair.security.UserPrincipal;
import com.dormrepair.service.RepairService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserAndUploadTest {

    @Test
    void adminCannotDowngradeOwnRole() {
        UserMapper userMapper = mock(UserMapper.class);
        AdminController controller = new AdminController(
                userMapper, mock(RepairMapper.class), mock(RepairService.class), new BCryptPasswordEncoder());
        User admin = user(1L, "admin", "ADMIN");
        when(userMapper.findById(1L)).thenReturn(admin);

        UserUpdateRequest request = new UserUpdateRequest();
        request.setRealName("张老师");
        request.setRole("STUDENT");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> controller.updateUser(1L, request, new UserPrincipal(admin)));
        assertEquals(400, ex.getStatus());
        verify(userMapper, never()).updateUser(any());
    }

    @Test
    void adminCanUpdateStudentAndHidePassword() {
        UserMapper userMapper = mock(UserMapper.class);
        AdminController controller = new AdminController(
                userMapper, mock(RepairMapper.class), mock(RepairService.class), new BCryptPasswordEncoder());
        User admin = user(1L, "admin", "ADMIN");
        User student = user(2L, "20241001", "STUDENT");
        when(userMapper.findById(2L)).thenReturn(student);

        UserUpdateRequest request = new UserUpdateRequest();
        request.setRealName("林晓雨");
        request.setRole("STUDENT");
        request.setPhone("13900001111");
        request.setBuildingName("1号楼");
        request.setRoomNo("204");

        var response = controller.updateUser(2L, request, new UserPrincipal(admin));
        assertEquals(200, response.code());
        assertNull(response.data().getPassword());
        assertEquals("204", response.data().getRoomNo());
        verify(userMapper).updateUser(any(User.class));
    }

    @Test
    void adminResetPasswordDefaultsTo123456() {
        UserMapper userMapper = mock(UserMapper.class);
        PasswordEncoder encoder = new BCryptPasswordEncoder();
        AdminController controller = new AdminController(
                userMapper, mock(RepairMapper.class), mock(RepairService.class), encoder);
        when(userMapper.findById(2L)).thenReturn(user(2L, "20241001", "STUDENT"));

        var response = controller.resetUserPassword(2L, new ResetPasswordRequest(null));
        assertEquals(200, response.code());
        var captor = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(userMapper).updatePassword(eq(2L), captor.capture());
        assertTrue(encoder.matches("123456", captor.getValue()));
    }

    @Test
    void fileUploadRejectsNonImageContent() {
        FileUploadController controller = new FileUploadController();
        MockMultipartFile fakePng = new MockMultipartFile(
                "file", "fake.png", "image/png", "not-an-image-bytes".getBytes());

        BusinessException ex = assertThrows(BusinessException.class, () -> controller.uploadImage(fakePng));
        assertEquals(400, ex.getStatus());
    }

    private User user(Long id, String username, String role) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setPassword("$2a$10$encoded");
        u.setRealName("测试用户");
        u.setRole(role);
        u.setStatus(1);
        return u;
    }
}
