package com.dormrepair.entity;

import java.time.LocalDateTime;

/**
 * 【代码分类】数据库设计与数据持久层（实体类）—— 成员 5 负责
 * 【核心功能】报修工单核心实体，映射表 repair_order，并承载联表查询出的学生、楼栋、房间及派单维修员信息。
 */
public class RepairOrder {
    private Long id;
    private String orderNo;
    private Long studentId;
    private Long buildingId;
    private Long roomId;
    private String title;
    private String description;
    private String category;
    private String urgency;
    private String contactPhone;
    private String expectedTimeSlot;
    private LocalDateTime lastRemindTime;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String studentName;
    private String buildingName;
    private String roomNo;
    private Long workerId;
    private String workerName;
    private String assignRemark;
    private LocalDateTime assignedTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }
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
    public LocalDateTime getLastRemindTime() { return lastRemindTime; }
    public void setLastRemindTime(LocalDateTime lastRemindTime) { this.lastRemindTime = lastRemindTime; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }
    public String getBuildingName() { return buildingName; }
    public void setBuildingName(String buildingName) { this.buildingName = buildingName; }
    public String getRoomNo() { return roomNo; }
    public void setRoomNo(String roomNo) { this.roomNo = roomNo; }
    public Long getWorkerId() { return workerId; }
    public void setWorkerId(Long workerId) { this.workerId = workerId; }
    public String getWorkerName() { return workerName; }
    public void setWorkerName(String workerName) { this.workerName = workerName; }
    public String getAssignRemark() { return assignRemark; }
    public void setAssignRemark(String assignRemark) { this.assignRemark = assignRemark; }
    public LocalDateTime getAssignedTime() { return assignedTime; }
    public void setAssignedTime(LocalDateTime assignedTime) { this.assignedTime = assignedTime; }
}
