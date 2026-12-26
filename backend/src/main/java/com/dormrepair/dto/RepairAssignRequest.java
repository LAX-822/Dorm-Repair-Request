package com.dormrepair.dto;

import jakarta.validation.constraints.NotNull;

public class RepairAssignRequest {
    @NotNull
    private Long workerId;
    private String remark;

    public Long getWorkerId() { return workerId; }
    public void setWorkerId(Long workerId) { this.workerId = workerId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
