package com.dormrepair.dto;

import com.dormrepair.entity.RepairAttachment;

import java.time.LocalDateTime;

/**
 * 【代码分类】接口层（DTO 响应数据模型）—— 成员 2 负责
 * 【核心功能】工单图片附件元数据响应结构（隔离底层私有存储路径，仅返回前端预览所需字段）。
 */
public record RepairAttachmentInfo(
        Long id,
        Long orderId,
        String stage,
        String originalName,
        String mediaType,
        Long fileSize,
        Integer width,
        Integer height,
        LocalDateTime createTime
) {
    public static RepairAttachmentInfo from(RepairAttachment attachment) {
        return new RepairAttachmentInfo(
                attachment.getId(),
                attachment.getOrderId(),
                attachment.getStage() == null ? "REPORT" : attachment.getStage(),
                attachment.getOriginalName(),
                attachment.getMediaType(),
                attachment.getFileSize(),
                attachment.getWidth(),
                attachment.getHeight(),
                attachment.getCreateTime()
        );
    }
}
