package com.dormrepair.entity;

public class DormRoom {
    private Long id;
    private Long buildingId;
    private String roomNo;
    private String floor;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getBuildingId() { return buildingId; }
    public void setBuildingId(Long buildingId) { this.buildingId = buildingId; }
    public String getRoomNo() { return roomNo; }
    public void setRoomNo(String roomNo) { this.roomNo = roomNo; }
    public String getFloor() { return floor; }
    public void setFloor(String floor) { this.floor = floor; }
}
