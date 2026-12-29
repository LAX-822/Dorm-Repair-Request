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

@RestController
@RequestMapping("/api/attachments")
public class AttachmentController {
    private final RepairAttachmentService attachmentService;

    public AttachmentController(RepairAttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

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

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id,
                                    @AuthenticationPrincipal UserPrincipal principal) {
        attachmentService.delete(id, principal);
        return ApiResponse.success("图片已删除", null);
    }
}
