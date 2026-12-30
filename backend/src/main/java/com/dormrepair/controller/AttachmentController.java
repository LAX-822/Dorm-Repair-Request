package com.dormrepair.controller;

import com.dormrepair.common.ApiResponse;
import com.dormrepair.security.UserPrincipal;
import com.dormrepair.service.RepairAttachmentService;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

/**
 * 【代码分类】后端接口层（REST Controller）
 * 【核心功能】工单图片附件访问与删除接口，挂载 /api/attachments。
 * 强制经 JWT 与工单归属权校验后以二进制流输出私有目录图片，并设置 nosniff 与禁止缓存响应头。
 */
@RestController
@RequestMapping("/api/attachments")
public class AttachmentController {
    private final RepairAttachmentService attachmentService;

    public AttachmentController(RepairAttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

    /**
     * 鉴权读取私有目录中的图片二进制流：
     * 校验工单访问权限后，附带 no-store（禁止缓存）与 nosniff（防 MIME 嗅探）安全响应头返回给前端 Blob 预览。
     */
    @GetMapping("/{id}/content")
    public ResponseEntity<ByteArrayResource> content(@PathVariable Long id,
                                                     @AuthenticationPrincipal UserPrincipal principal) {
        RepairAttachmentService.StoredImage image = attachmentService.read(id, principal);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.mediaType()))
                .contentLength(image.bytes().length)
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(image.originalName(), StandardCharsets.UTF_8).build().toString())
                .body(new ByteArrayResource(image.bytes()));
    }

    /** 删除指定图片附件（仅上传者或管理员在允许状态下可删除，同步清理数据库与磁盘文件） */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id,
                                    @AuthenticationPrincipal UserPrincipal principal) {
        attachmentService.delete(id, principal);
        return ApiResponse.success("图片已删除", null);
    }
}
