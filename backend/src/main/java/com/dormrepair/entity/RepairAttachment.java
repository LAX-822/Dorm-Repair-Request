package com.dormrepair.entity;

import java.time.LocalDateTime;

/**
 * 【代码分类】数据库设计与数据持久层（实体类）—— 成员 5 负责
 * 【核心功能】报修图片附件实体，映射表 repair_attachment（支持 REPORT 报修现场 / RESOLVE 完工留痕双阶段）。
 */
public class RepairAttachment {
    private Long id;
    private Long orderId;
    private Long uploaderId;
    private String stage;
    private String storageKey;
    private String originalName;
    private String mediaType;
    private Long fileSize;
    private Integer width;
    private Integer height;
    private LocalDateTime createTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public Long getUploaderId() { return uploaderId; }
    public void setUploaderId(Long uploaderId) { this.uploaderId = uploaderId; }
    public String getStage() { return stage; }
    public void setStage(String stage) { this.stage = stage; }
    public String getStorageKey() { return storageKey; }
    public void setStorageKey(String storageKey) { this.storageKey = storageKey; }
    public String getOriginalName() { return originalName; }
    public void setOriginalName(String originalName) { this.originalName = originalName; }
    public String getMediaType() { return mediaType; }
    public void setMediaType(String mediaType) { this.mediaType = mediaType; }
    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
    public Integer getWidth() { return width; }
    public void setWidth(Integer width) { this.width = width; }
    public Integer getHeight() { return height; }
    public void setHeight(Integer height) { this.height = height; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
}
