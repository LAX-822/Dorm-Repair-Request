package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public class RepairSubmitRequest {
    @NotNull
    private Long buildingId;
    @NotNull
    private Long roomId;
    @NotBlank @Size(max = 100)
    private String title;
    @NotBlank @Size(max = 1000)
    private String description;
    @NotBlank
    @Size(max = 30, message = "报修分类不能超过 30 个字符")
    private String category;
    @Size(max = 20, message = "紧急程度参数无效")
    private String urgency = "NORMAL";
    @Size(max = 5, message = "最多上传 5 张现场图片")
    private List<String> imageUrls;

    public Long getBuildingId() { return buildingId; }
    public void setBuildingId(Long buildingId) { this.buildingId = buildingId; }
    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getUrgency() { return urgency; }
    public void setUrgency(String urgency) { this.urgency = urgency; }
    public List<String> getImageUrls() { return imageUrls; }
    public void setImageUrls(List<String> imageUrls) { this.imageUrls = imageUrls; }
}
