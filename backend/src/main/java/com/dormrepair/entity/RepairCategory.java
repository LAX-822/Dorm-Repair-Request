package com.dormrepair.entity;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【代码分类】数据库设计与数据持久层（实体类）—— 成员 5 负责
 * 【核心功能】报修故障分类实体，映射表 repair_category（支持动态增删改及启停管理）。
 */
public class RepairCategory {
    private Long id;
    @NotBlank(message = "分类名称不能为空")
    @Size(max = 30, message = "分类名称不能超过 30 个字符")
    private String name;
    @Size(max = 200, message = "分类说明不能超过 200 个字符")
    private String description;
    @Min(value = 0, message = "分类状态无效")
    @Max(value = 1, message = "分类状态无效")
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
