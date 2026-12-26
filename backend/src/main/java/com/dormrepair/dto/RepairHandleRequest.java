package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;

public class RepairHandleRequest {
    @NotBlank
    private String handleStatus;
    private String handleResult;

    public String getHandleStatus() { return handleStatus; }
    public void setHandleStatus(String handleStatus) { this.handleStatus = handleStatus; }
    public String getHandleResult() { return handleResult; }
    public void setHandleResult(String handleResult) { this.handleResult = handleResult; }
}
