package com.dormrepair.entity;

public class DormRoom {
    private Long id;
    private Long buildingId;
    private String roomNo;
    private String floor;
    private Integer status;
    private String buildingName;
    private Integer buildingStatus;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getBuildingId() { return buildingId; }
    public void setBuildingId(Long buildingId) { this.buildingId = buildingId; }
    public String getRoomNo() { return roomNo; }
    public void setRoomNo(String roomNo) { this.roomNo = roomNo; }
    public String getFloor() { return floor; }
    public void setFloor(String floor) { this.floor = floor; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public String getBuildingName() { return buildingName; }
    public void setBuildingName(String buildingName) { this.buildingName = buildingName; }
    public Integer getBuildingStatus() { return buildingStatus; }
    public void setBuildingStatus(Integer buildingStatus) { this.buildingStatus = buildingStatus; }
}
