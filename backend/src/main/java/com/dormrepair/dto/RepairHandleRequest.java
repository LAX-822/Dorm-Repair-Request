package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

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
