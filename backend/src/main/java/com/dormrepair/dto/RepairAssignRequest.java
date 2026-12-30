package com.dormrepair.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 【代码分类】接口层（DTO 请求参数校验）—— 成员 2 负责
 * 【核心功能】管理员派单或改派工单请求参数（校验目标维修员 ID 与分配备注）。
 */
public class RepairAssignRequest {
    @NotNull(message = "请选择维修人员")
    private Long workerId;
    @Size(max = 500, message = "分配备注不能超过 500 个字符")
    private String remark;

    public Long getWorkerId() { return workerId; }
    public void setWorkerId(Long workerId) { this.workerId = workerId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
