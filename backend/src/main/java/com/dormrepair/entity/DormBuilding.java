package com.dormrepair.entity;

/**
 * 【代码分类】数据库设计与数据持久层（实体类）—— 成员 5 负责
 * 【核心功能】宿舍楼栋实体，映射表 dorm_building（记录楼栋名称、说明及启停状态）。
 */
public class DormBuilding {
    private Long id;
    private String name;
    private String description;
    private Integer status;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
}
