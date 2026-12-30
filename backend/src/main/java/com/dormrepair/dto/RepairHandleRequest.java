package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【代码分类】接口层（DTO 请求参数校验）—— 成员 2 负责
 * 【核心功能】维修员提交工单处理进度（维修中/已完工）与维修说明的请求参数。
 */
public class RepairHandleRequest {
    @NotBlank(message = "请选择处理状态")
    private String handleStatus;
    @Size(max = 1000, message = "维修说明不能超过 1000 个字符")
    private String handleResult;

    public String getHandleStatus() { return handleStatus; }
    public void setHandleStatus(String handleStatus) { this.handleStatus = handleStatus; }
    public String getHandleResult() { return handleResult; }
    public void setHandleResult(String handleResult) { this.handleResult = handleResult; }
}
