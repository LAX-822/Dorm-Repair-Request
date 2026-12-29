package com.dormrepair.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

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
