package com.dormrepair.service;

import com.dormrepair.common.BusinessException;
import com.dormrepair.entity.RepairAttachment;
import com.dormrepair.entity.RepairOrder;
import com.dormrepair.entity.User;
import com.dormrepair.mapper.AttachmentMapper;
import com.dormrepair.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 【代码分类】后端核心业务与智能服务层（单元测试）—— 成员 3 负责
 * 【核心功能】验证 REPORT/RESOLVE 双阶段图片上传校验、ImageIO 压缩重编码与私有存储读写删逻辑。
 */
class RepairAttachmentServiceTest {
    private AttachmentMapper attachmentMapper;
    private RepairService repairService;
    private RepairAttachmentService service;

    @TempDir
    Path storageDirectory;

    @BeforeEach
    void setUp() {
        attachmentMapper = mock(AttachmentMapper.class);
        repairService = mock(RepairService.class);
        service = new RepairAttachmentService(attachmentMapper, repairService, storageDirectory.toString());
    }

    @Test
    void rejectsNonImageContentEvenWhenNamedAsPng() throws Exception {
        UserPrincipal student = principal("STUDENT");
        when(repairService.detail(eq(1L), eq(student))).thenReturn(submittedOrder());
        when(attachmentMapper.countByOrder(1L)).thenReturn(0L);
        MockMultipartFile fakeImage = new MockMultipartFile(
                "file", "proof.png", "image/png", "not really an image".getBytes());

        BusinessException exception = assertThrows(
                BusinessException.class, () -> service.upload(1L, fakeImage, student));

        assertEquals(400, exception.getStatus());
        verify(attachmentMapper, never()).insert(any());
        try (var files = Files.list(storageDirectory)) {
            assertFalse(files.findAny().isPresent());
        }
    }

    @Test
    void storesReencodedPngForSubmittedOrder() throws Exception {
        UserPrincipal student = principal("STUDENT");
        when(repairService.detail(eq(1L), eq(student))).thenReturn(submittedOrder());
        when(attachmentMapper.countByOrder(1L)).thenReturn(0L);
        ByteArrayOutputStream pngBytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(8, 6, BufferedImage.TYPE_INT_RGB), "png", pngBytes);
        MockMultipartFile image = new MockMultipartFile("file", "room.png", "image/png", pngBytes.toByteArray());

        var attachment = service.upload(1L, image, student);

        assertEquals("image/png", attachment.mediaType());
        assertEquals(8, attachment.width());
        assertEquals(6, attachment.height());
        try (var files = Files.list(storageDirectory)) {
            Path storedFile = files.findFirst().orElseThrow();
            assertTrue(Files.size(storedFile) > 0);
            assertTrue(storedFile.getFileName().toString().endsWith(".png"));
        }
        verify(attachmentMapper).insert(any());
    }

    @Test
    void workerCannotUploadStudentAttachment() {
        UserPrincipal worker = principal("WORKER");
        MockMultipartFile image = new MockMultipartFile("file", "room.png", "image/png", new byte[]{1});

        BusinessException exception = assertThrows(
                BusinessException.class, () -> service.upload(1L, image, worker));

        assertEquals(403, exception.getStatus());
        verifyNoInteractions(attachmentMapper, repairService);
    }

    @Test
    void deniesReadingAttachmentWhenOrderIsNotVisible() {
        UserPrincipal student = principal("STUDENT");
        RepairAttachment attachment = new RepairAttachment();
        attachment.setId(9L);
        attachment.setOrderId(1L);
        when(attachmentMapper.findById(9L)).thenReturn(attachment);
        when(repairService.detail(1L, student)).thenThrow(new BusinessException(403, "不能查看该工单"));

        BusinessException exception = assertThrows(
                BusinessException.class, () -> service.read(9L, student));

        assertEquals(403, exception.getStatus());
        verify(repairService).detail(1L, student);
    }

    @Test
    void reencodesSmallJpegIntoStandardRgbAndLocksOrder() throws Exception {
        UserPrincipal student = principal("STUDENT");
        when(repairService.detail(eq(1L), eq(student))).thenReturn(submittedOrder());
        when(attachmentMapper.countByOrder(1L)).thenReturn(0L);
        ByteArrayOutputStream jpgBytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(12, 10, BufferedImage.TYPE_BYTE_GRAY), "jpg", jpgBytes);
        MockMultipartFile image = new MockMultipartFile("file", "gray.jpg", "image/jpeg", jpgBytes.toByteArray());

        var attachment = service.upload(1L, image, student);

        assertEquals("image/jpeg", attachment.mediaType());
        assertEquals(12, attachment.width());
        assertEquals(10, attachment.height());
        verify(repairService).lockOrder(1L);
        verify(attachmentMapper).insert(any());
    }

    @Test
    void studentCanDeleteOwnAttachmentWhileOrderIsSubmitted() throws Exception {
        UserPrincipal student = principal("STUDENT");
        Path stored = storageDirectory.resolve("sample.png");
        Files.write(stored, new byte[]{1, 2, 3});
        RepairAttachment attachment = new RepairAttachment();
        attachment.setId(7L);
        attachment.setOrderId(1L);
        attachment.setStorageKey("sample.png");
        when(attachmentMapper.findById(7L)).thenReturn(attachment);
        when(repairService.detail(1L, student)).thenReturn(submittedOrder());

        service.delete(7L, student);

        verify(repairService).lockOrder(1L);
        verify(attachmentMapper).deleteById(7L);
        assertFalse(Files.exists(stored));
    }

    @Test
    void rejectsDeletingAttachmentAfterOrderAssigned() {
        UserPrincipal student = principal("STUDENT");
        RepairAttachment attachment = new RepairAttachment();
        attachment.setId(7L);
        attachment.setOrderId(1L);
        attachment.setStorageKey("sample.png");
        RepairOrder assigned = new RepairOrder();
        assigned.setId(1L);
        assigned.setStatus("ASSIGNED");
        when(attachmentMapper.findById(7L)).thenReturn(attachment);
        when(repairService.detail(1L, student)).thenReturn(assigned);

        BusinessException exception = assertThrows(
                BusinessException.class, () -> service.delete(7L, student));

        assertEquals(400, exception.getStatus());
        verify(attachmentMapper, never()).deleteById(any());
    }

    @Test
    void workerCanUploadResolveAttachmentForProcessingOrder() throws Exception {
        UserPrincipal worker = principal("WORKER");
        RepairOrder processing = new RepairOrder();
        processing.setId(1L);
        processing.setStatus("PROCESSING");
        when(repairService.detail(eq(1L), eq(worker))).thenReturn(processing);
        when(attachmentMapper.countByOrderAndStage(1L, "RESOLVE")).thenReturn(0L);
        ByteArrayOutputStream pngBytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB), "png", pngBytes);
        MockMultipartFile image = new MockMultipartFile("file", "fixed.png", "image/png", pngBytes.toByteArray());

        var info = service.upload(1L, image, "RESOLVE", worker);

        assertEquals("RESOLVE", info.stage());
        assertEquals("image/png", info.mediaType());
        verify(attachmentMapper).insert(any());
    }

    private RepairOrder submittedOrder() {
        RepairOrder order = new RepairOrder();
        order.setId(1L);
        order.setStatus("SUBMITTED");
        return order;
    }

    private UserPrincipal principal(String role) {
        User user = new User();
        user.setId(2L);
        user.setUsername("test-user");
        user.setRealName("测试用户");
        user.setRole(role);
        user.setStatus(1);
        return new UserPrincipal(user);
    }
}
