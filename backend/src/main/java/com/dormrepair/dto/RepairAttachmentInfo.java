package com.dormrepair.dto;

import com.dormrepair.entity.RepairAttachment;

import java.time.LocalDateTime;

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
