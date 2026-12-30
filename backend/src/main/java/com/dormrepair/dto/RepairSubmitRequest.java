package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 【代码分类】接口层（DTO 请求参数校验）—— 成员 2 负责
 * 【核心功能】学生提交报修工单的请求参数（校验楼栋、房间、标题、故障描述、分类、紧急程度与上门时段）。
 */
public class RepairSubmitRequest {
    @NotNull(message = "请选择宿舍楼")
    private Long buildingId;
    @NotNull(message = "请选择房间")
    private Long roomId;
    @NotBlank(message = "请输入报修标题")
    @Size(max = 100, message = "报修标题不能超过 100 个字符")
    private String title;
    @NotBlank(message = "请输入故障描述")
    @Size(max = 1000, message = "故障描述不能超过 1000 个字符")
    private String description;
    @NotBlank(message = "请选择故障分类")
    @Size(max = 30, message = "报修分类不能超过 30 个字符")
    private String category;
    @Size(max = 20, message = "紧急程度参数无效")
    private String urgency = "NORMAL";
    @Size(max = 20, message = "联系电话不能超过 20 个字符")
    private String contactPhone;
    @Size(max = 50, message = "期望上门时段不能超过 50 个字符")
    private String expectedTimeSlot;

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
    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
    public String getExpectedTimeSlot() { return expectedTimeSlot; }
    public void setExpectedTimeSlot(String expectedTimeSlot) { this.expectedTimeSlot = expectedTimeSlot; }
}
